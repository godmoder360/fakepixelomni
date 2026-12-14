package com.godmoder360.fpomni.dungeons

import com.godmoder360.fpomni.config.ConfigManager
import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.config.Keybind
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.Scheduler
import com.godmoder360.fpomni.core.SkyBlockState
import com.google.gson.JsonArray
import com.google.gson.JsonPrimitive
import net.minecraft.init.Blocks
import net.minecraft.util.Vec3
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.inventory.ItemReader
import com.godmoder360.fpomni.render.WorldRender
import net.minecraft.client.Minecraft
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.BlockPos
import net.minecraft.util.MovingObjectPosition
import net.minecraftforge.client.event.RenderWorldLastEvent
import net.minecraftforge.event.world.WorldEvent
import net.minecraftforge.fml.common.gameevent.InputEvent
import net.minecraftforge.fml.common.gameevent.TickEvent
import org.lwjgl.input.Keyboard
import java.io.File

object BreakerModule : Module(
    "breaker", "Dungeonbreaker Waypoints", Category.DUNGEONS, "Mark blocks to break, per room (needs Aetheria)"
) {
    private val key = setting(Keybind("key", "Mark key", "Adds or removes the block you are looking at", Keyboard.KEY_B))
    private val numbers = setting(Toggle("numbers", "Show order", "Number the blocks in the order marked", true))

    private val routes by lazy { BreakerRoutes(JsonStore.read(file())) }
    private val nameKeyBind = setting(Keybind("nameKey", "Name key", "Names the block you are looking at", Keyboard.KEY_N))
    private val linkKey = setting(Keybind("linkKey", "Path key", "Press on waypoint 1, then on waypoint 2", Keyboard.KEY_P))

    private val paths by lazy { JsonStore.read(pathsFile()) }
    private fun pathsFile() = File(GameData.configDir, "dungeonbreaker_paths.json")
    private var linkFrom: Pair<String, BreakerRoutes.Block>? = null
    private val computed = HashMap<Pair<BlockPos, BlockPos>, BreakerRouter.Route?>()
    private var recording = false
    private val hit = HashMap<BlockPos, Long>()

    private fun file() = File(GameData.configDir, "dungeonbreaker.json")

    private val names by lazy { JsonStore.read(namesFile()) }
    private fun namesFile() = File(GameData.configDir, "dungeonbreaker_names.json")

    private fun nameKey(room: String, b: BreakerRoutes.Block) = "$room|${b.x},${b.y},${b.z}"

    private fun save() {
        ConfigManager.writer.write(file(), routes.data)
        WaypointExport.run()
    }

    private fun say(text: String) = Notifications.show(text, 2)

    /** The room you are standing in, if Aetheria has identified it. */
    private fun room(): AetheriaRooms.Room? {
        val player = Minecraft.getMinecraft().thePlayer ?: return null
        val room = AetheriaRooms.current() ?: return null
        return room.takeIf { it.contains(Math.floor(player.posX).toInt(), Math.floor(player.posZ).toInt()) }
    }

    private fun lookedAt(): BlockPos? {
        val target = Minecraft.getMinecraft().objectMouseOver ?: return null
        if (target.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return null
        return target.blockPos
    }

    private fun local(room: AetheriaRooms.Room, pos: BlockPos): BreakerRoutes.Block? {
        if (!room.contains(pos.x, pos.z)) return null
        return AetheriaRooms.toRoom(pos)?.let { BreakerRoutes.Block(it.x, it.y, it.z) }
    }

    private val UNBREAKABLE by lazy {
        setOf(Blocks.bedrock, Blocks.barrier, Blocks.chest, Blocks.trapped_chest, Blocks.lever,
            Blocks.skull, Blocks.command_block, Blocks.end_portal_frame, Blocks.obsidian)
    }

    private fun toggleLookedAt() {
        val room = room() ?: return say("§cRoom not identified yet. Turn on Aetheria's Secrets setting.")
        val pos = lookedAt() ?: return say("§cLook at a block")
        val block = local(room, pos) ?: return say("§cThat block is outside this room")
        if (routes.remove(room.name, block)) say("§eRemoved from ${room.name}")
        else if (routes.add(room.name, block)) say("§aMarked in ${room.name}")
        save()
    }

    /** The looked-at waypoint, marking it first if needed. */
    private fun waypoint(): Pair<String, BreakerRoutes.Block>? {
        val room = room()
        val block = room?.let { r -> lookedAt()?.let { local(r, it) } }
        if (room == null || block == null) {
            say("§cLook at a block in a room Aetheria has identified")
            return null
        }
        if (block !in routes.blocks(room.name)) {
            if (!routes.add(room.name, block)) return null
            save()
        }
        return room.name to block
    }

    private fun rename() {
        val (room, block) = waypoint() ?: return
        val key = nameKey(room, block)
        Scheduler.later {
            Minecraft.getMinecraft().displayGuiScreen(NameScreen(names.get(key)?.asString ?: "") { text ->
                if (text.isEmpty()) names.remove(key) else names.addProperty(key, text)
                ConfigManager.writer.write(namesFile(), names)
                WaypointExport.run()
            })
        }
    }

    private fun text(b: BreakerRoutes.Block) = "${b.x},${b.y},${b.z}"

    private fun links(room: String): List<String> = paths.get(room)?.asJsonArray?.map { it.asString } ?: emptyList()

    private fun setLinks(room: String, list: List<String>) {
        paths.add(room, JsonArray().also { a -> list.forEach { a.add(JsonPrimitive(it)) } })
        computed.clear()
        ConfigManager.writer.write(pathsFile(), paths)
        WaypointExport.run()
    }

    private fun link() {
        val (room, block) = waypoint() ?: return
        val first = linkFrom
        if (first == null || first.first != room) {
            linkFrom = room to block
            say("§aPath start set. Look at waypoint 2 and press again")
            return
        }
        linkFrom = null
        if (first.second == block) {
            // Same waypoint twice removes its paths.
            setLinks(room, links(room).filter { text(block) !in it.split(">") })
            say("§ePaths at this waypoint removed")
        } else {
            setLinks(room, (links(room) + "${text(first.second)}>${text(block)}").distinct())
            say("§aPath created")
        }
    }

    private fun cell(p: BreakerRouter.P): BreakerRouter.Cell {
        val world = Minecraft.getMinecraft().theWorld ?: return BreakerRouter.Cell.BLOCKED
        val pos = BlockPos(p.x, p.y, p.z)
        val block = world.getBlockState(pos).block
        return when {
            !block.material.blocksMovement() -> BreakerRouter.Cell.AIR
            block in UNBREAKABLE || world.getTileEntity(pos) != null -> BreakerRouter.Cell.BLOCKED
            else -> BreakerRouter.Cell.BREAKABLE
        }
    }

    private fun drawBlock(p: BreakerRouter.P, color: Int, partial: Float) = WorldRender.box(
        AxisAlignedBB(p.x.toDouble(), p.y.toDouble(), p.z.toDouble(), p.x + 1.0, p.y + 1.0, p.z + 1.0), color, partial
    )

    /** Chevrons from [a] to [b], sliding towards [b]. */
    private fun arrows(a: Vec3, b: Vec3, partial: Float) {
        val length = a.distanceTo(b)
        if (length < 0.1) return
        val d = b.subtract(a).normalize()
        var side = d.crossProduct(Vec3(0.0, 1.0, 0.0))
        side = if (side.lengthVector() < 0.1) Vec3(1.0, 0.0, 0.0) else side.normalize()
        var t = (System.currentTimeMillis() % 1000) / 1000.0
        while (t <= length) {
            val tip = a.addVector(d.xCoord * t, d.yCoord * t, d.zCoord * t)
            for (s in listOf(0.3, -0.3)) WorldRender.line(
                tip.xCoord, tip.yCoord, tip.zCoord,
                tip.xCoord - d.xCoord * 0.4 + side.xCoord * s,
                tip.yCoord - d.yCoord * 0.4 + side.yCoord * s,
                tip.zCoord - d.zCoord * 0.4 + side.zCoord * s,
                0xFF00FFFF.toInt(), partial
            )
            t += 1.0
        }
    }

    private fun drawPaths(room: AetheriaRooms.Room, partial: Float) {
        val marks = routes.blocks(room.name)
        for (link in links(room.name)) {
            val ends = link.split(">")
            val from = marks.firstOrNull { text(it) == ends.first() } ?: continue
            val to = marks.firstOrNull { text(it) == ends.last() } ?: continue
            val a = AetheriaRooms.toWorld(BlockPos(from.x, from.y, from.z)) ?: continue
            val b = AetheriaRooms.toWorld(BlockPos(to.x, to.y, to.z)) ?: continue
            drawBlock(BreakerRouter.P(a.x, a.y, a.z), 0xFF00FF00.toInt(), partial)
            drawBlock(BreakerRouter.P(b.x, b.y, b.z), 0xFFFF0000.toInt(), partial)
            for ((mark, pos) in listOf(from to a, to to b)) names.get(nameKey(room.name, mark))?.let {
                WorldRender.label("§b${it.asString}", pos.x + 0.5, pos.y + 1.6, pos.z + 0.5, partial)
            }
            // Same level: straight arrows. Different level: a dig route, worked out once.
            // containsKey, so a failed search is not repeated every frame.
            if (a.y != b.y && (a to b) !in computed.keys) computed[a to b] = run {
                val start = BreakerRouter.feet(BreakerRouter.P(a.x, a.y, a.z), ::cell)
                val goal = BreakerRouter.feet(BreakerRouter.P(b.x, b.y, b.z), ::cell)
                BreakerRouter.find(start, goal, ::cell).also {
                    if (it == null) say("§cNo dig route found, showing a straight line")
                    else if (it.breaks.size > 20) say("§eRoute needs ${it.breaks.size} blocks; you have 20 charges")
                }
            }
            val route = computed[a to b]
            if (route == null) {
                arrows(Vec3(a.x + 0.5, a.y + 1.2, a.z + 0.5), Vec3(b.x + 0.5, b.y + 1.2, b.z + 0.5), partial)
                continue
            }
            for (p in route.breaks) if (cell(p) != BreakerRouter.Cell.AIR) drawBlock(p, 0xFFFFFF00.toInt(), partial)
            route.feet.zipWithNext { p, q ->
                arrows(Vec3(p.x + 0.5, p.y + 0.5, p.z + 0.5), Vec3(q.x + 0.5, q.y + 0.5, q.z + 0.5), partial)
            }
        }
    }

    /** While recording, a block you break with the Dungeonbreaker is marked. */
    private fun watchBreaking() {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld ?: return
        val held = mc.thePlayer?.heldItem
        val now = System.currentTimeMillis()
        if (mc.currentScreen == null && mc.gameSettings.keyBindAttack.isKeyDown &&
            held != null && ItemReader.id(held) == "DUNGEONBREAKER"
        ) lookedAt()?.let { if (!world.isAirBlock(it)) hit[it] = now }
        if (hit.isEmpty()) return
        val room = room()
        val iterator = hit.entries.iterator()
        while (iterator.hasNext()) {
            val (pos, time) = iterator.next()
            if (now - time > 1_000) iterator.remove()
            else if (world.isAirBlock(pos)) {
                iterator.remove()
                if (room == null) continue
                val block = local(room, pos) ?: continue
                if (routes.add(room.name, block)) save()
            }
        }
    }

    private fun draw(partial: Float) {
        val world = Minecraft.getMinecraft().theWorld ?: return
        val room = room() ?: return
        drawPaths(room, partial)
        routes.blocks(room.name).forEachIndexed { i, b ->
            val pos = AetheriaRooms.toWorld(BlockPos(b.x, b.y, b.z)) ?: return
            // Broken blocks drop out, so only what is left to break shows.
            if (world.isAirBlock(pos)) return@forEachIndexed
            val x = pos.x.toDouble()
            val y = pos.y.toDouble()
            val z = pos.z.toDouble()
            WorldRender.box(AxisAlignedBB(x, y, z, x + 1, y + 1, z + 1), 0xFFFF8800.toInt(), partial)
            if (numbers.value) WorldRender.label("§6${i + 1} ${names.get(nameKey(room.name, b))?.asString ?: ""}", x + 0.5, y + 1.2, z + 0.5, partial)
        }
    }

    override fun register() {
        on<InputEvent.KeyInputEvent> {
            val pressed = Keyboard.getEventKey()
            if (pressed != 0 && Keyboard.getEventKeyState() && Minecraft.getMinecraft().currentScreen == null &&
                (AetheriaRooms.current() != null || SkyBlockState.location.contains("Catacombs", true))
            ) when (pressed) {
                key.value -> toggleLookedAt()
                nameKeyBind.value -> rename()
                linkKey.value -> link()
            }
        }
        on<TickEvent.ClientTickEvent> { if (recording) watchBreaking() }
        on<RenderWorldLastEvent> { draw(it.partialTicks) }
        on<WorldEvent.Load> {
            recording = false
            hit.clear()
            computed.clear()
            linkFrom = null
        }
        Commands.register("dbw", "/fpomni dbw record|undo|clear|list - Dungeonbreaker waypoints") { args, reply ->
            if (!AetheriaRooms.present) {
                reply("Needs Aetheria's SkyBlock Mod for room detection")
                return@register
            }
            val here = room()
            when (args.firstOrNull()?.lowercase()) {
                "record" -> {
                    recording = !recording
                    hit.clear()
                    reply(if (recording) "Recording: blocks you break with the Dungeonbreaker are marked" else "Stopped recording")
                }
                "name" -> {
                    val block = here?.let { r -> lookedAt()?.let { local(r, it) } }
                    val text = args.drop(1).joinToString(" ")
                    if (here == null || block == null || block !in routes.blocks(here.name) || text.isEmpty()) {
                        reply("Look at a marked block: /fpomni dbw name <text>")
                    } else {
                        names.addProperty(nameKey(here.name, block), text)
                        ConfigManager.writer.write(namesFile(), names)
                        WaypointExport.run()
                        reply("Named '$text'")
                    }
                }
                "undo" -> reply(
                    if (here != null && routes.undo(here.name)) "Removed the last mark".also { save() }
                    else "Nothing to undo here"
                )
                "clear" -> if (here == null) reply("Room not identified") else {
                    routes.clear(here.name)
                    save()
                    reply("Cleared ${here.name}")
                }
                "list" -> {
                    if (routes.summary().isEmpty()) reply("No rooms marked yet")
                    routes.summary().forEach { reply("${it.first}: ${it.second}") }
                }
                else -> reply("Room: ${here?.name ?: "not identified"}. Use record, name, undo, clear or list")
            }
        }
    }
}
