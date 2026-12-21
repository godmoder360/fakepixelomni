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
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.inventory.ItemReader
import com.godmoder360.fpomni.render.WorldRender
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiChat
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
    "breaker", "Dungeonbreaker Waypoints", Category.DUNGEONS, "Named block waypoints and paths, per room (needs Aetheria)"
) {
    private val key = setting(Keybind("key", "Mark key", "Adds or removes the block you are looking at", Keyboard.KEY_B))
    private val pathKey = setting(Keybind("pathKey", "Path key", "Press on a start block, then on an end block", Keyboard.KEY_N))
    private val numbers = setting(Toggle("numbers", "Show order", "Number the blocks in the order marked", true))

    private val routes by lazy {
        BreakerRoutes(JsonStore.read(file())).also { r ->
            GameData.items.json("data/waypoints.json")?.let { if (r.seed(it)) ConfigManager.writer.write(file(), r.data) }
        }
    }
    private var pathStart: Pair<String, BreakerRoutes.Block>? = null
    private var recording = false
    private val hit = HashMap<BlockPos, Long>()

    private fun file() = File(GameData.configDir, "dungeonbreaker.json")

    /** A second copy in its own folder, ready to send to someone. */
    private fun exportFile() = File(GameData.configDir, "export/waypoints.json")

    private fun save() {
        ConfigManager.writer.write(file(), routes.data)
        ConfigManager.writer.write(exportFile(), routes.data)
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

    private fun toggleLookedAt() {
        val room = room() ?: return say("§cRoom not identified yet. Turn on Aetheria's Secrets setting.")
        val pos = lookedAt() ?: return say("§cLook at a block")
        val block = local(room, pos) ?: return say("§cThat block is outside this room")
        if (routes.remove(room.name, block)) say("§eRemoved from ${room.name}")
        else if (routes.add(room.name, block)) say("§aMarked in ${room.name}")
        save()
    }

    /** Sneak + mark key: mark the block if needed, then open chat ready for its name. */
    private fun nameLookedAt() {
        val room = room() ?: return say("§cRoom not identified yet. Turn on Aetheria's Secrets setting.")
        val pos = lookedAt() ?: return say("§cLook at a block")
        val block = local(room, pos) ?: return say("§cThat block is outside this room")
        if (routes.add(room.name, block)) save()
        Scheduler.later { Minecraft.getMinecraft().displayGuiScreen(GuiChat("/fpomni dbw name ")) }
    }

    private fun markPath() {
        val room = room() ?: return say("§cRoom not identified yet. Turn on Aetheria's Secrets setting.")
        val pos = lookedAt() ?: return say("§cLook at a block")
        val block = local(room, pos) ?: return say("§cThat block is outside this room")
        val start = pathStart?.takeIf { it.first == room.name }?.second
        if (start == null) {
            pathStart = room.name to block
            say("§bPath start set. Look at the end block and press the path key again.")
        } else if (routes.addPath(room.name, start, block)) {
            pathStart = null
            save()
            say("§aPath added. Name it with /fpomni dbw path name <name>")
        } else say("§cThe end must be a different block")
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
        routes.blocks(room.name).forEachIndexed { i, b ->
            val pos = AetheriaRooms.toWorld(BlockPos(b.x, b.y, b.z)) ?: return
            // Broken blocks drop out, so only what is left to break shows.
            if (world.isAirBlock(pos)) return@forEachIndexed
            val x = pos.x.toDouble()
            val y = pos.y.toDouble()
            val z = pos.z.toDouble()
            WorldRender.box(AxisAlignedBB(x, y, z, x + 1, y + 1, z + 1), 0xFFFF8800.toInt(), partial)
            val number = if (numbers.value) "§6${i + 1}" else ""
            val text = listOf(number, b.name).filter { it.isNotEmpty() }.joinToString(" §f")
            if (text.isNotEmpty()) WorldRender.label(text, x + 0.5, y + 1.2, z + 0.5, partial)
        }
        for (path in routes.paths(room.name)) {
            val a = AetheriaRooms.toWorld(BlockPos(path.from.x, path.from.y, path.from.z)) ?: continue
            val b = AetheriaRooms.toWorld(BlockPos(path.to.x, path.to.y, path.to.z)) ?: continue
            WorldRender.line(a.x + 0.5, a.y + 0.5, a.z + 0.5, b.x + 0.5, b.y + 0.5, b.z + 0.5, 0xFF33DDFF.toInt(), partial)
            val mark = if (path.name.isEmpty()) "§bstart" else "§b${path.name}"
            WorldRender.label(mark, a.x + 0.5, a.y + 1.5, a.z + 0.5, partial)
            WorldRender.label("§bend", b.x + 0.5, b.y + 1.5, b.z + 0.5, partial)
        }
        pathStart?.takeIf { it.first == room.name }?.second?.let { s ->
            val p = AetheriaRooms.toWorld(BlockPos(s.x, s.y, s.z)) ?: return@let
            val box = AxisAlignedBB(p.x.toDouble(), p.y.toDouble(), p.z.toDouble(), p.x + 1.0, p.y + 1.0, p.z + 1.0)
            WorldRender.box(box, 0xFF33DDFF.toInt(), partial)
        }
    }

    override fun register() {
        on<InputEvent.KeyInputEvent> {
            val mc = Minecraft.getMinecraft()
            if (mc.currentScreen != null || !Keyboard.getEventKeyState() || AetheriaRooms.current() == null) return@on
            val pressed = Keyboard.getEventKey()
            if (pressed == 0) return@on
            if (pressed == key.value) {
                if (mc.thePlayer?.isSneaking == true) nameLookedAt() else toggleLookedAt()
            } else if (pressed == pathKey.value) markPath()
        }
        on<TickEvent.ClientTickEvent> { if (recording) watchBreaking() }
        on<RenderWorldLastEvent> { draw(it.partialTicks) }
        on<WorldEvent.Load> {
            recording = false
            hit.clear()
            pathStart = null
        }
        Commands.register("dbw", "/fpomni dbw name|path|record|undo|clear|list|export - room waypoints") { args, reply ->
            val action = args.firstOrNull()?.lowercase()
            if (action == "export") {
                save()
                reply("Saved to ${exportFile().absolutePath}")
                reply("Send me that file to have the waypoints added to the mod")
                return@register
            }
            if (action == "list") {
                if (routes.summary().isEmpty()) reply("No rooms marked yet")
                routes.summary().forEach { reply("${it.first}: ${it.second} blocks, ${it.third} paths") }
                return@register
            }
            if (!AetheriaRooms.present) {
                reply("Needs Aetheria's SkyBlock Mod for room detection")
                return@register
            }
            val here = room()
            if (action == "record") {
                recording = !recording
                hit.clear()
                reply(if (recording) "Recording: blocks you break with the Dungeonbreaker are marked" else "Stopped recording")
                return@register
            }
            if (here == null) {
                reply("Room not identified")
                return@register
            }
            val sub = args.getOrNull(1)?.lowercase()
            when (action) {
                "name" -> {
                    val name = args.drop(1).joinToString(" ")
                    val target = lookedAt()?.let { local(here, it) }
                    if (name.isNotEmpty() && routes.name(here.name, target, name)) {
                        save()
                        reply("Named: $name")
                    } else reply("Mark a block first, then /fpomni dbw name <name>")
                }
                "path" -> if (sub == "name" && args.size > 2 && routes.namePath(here.name, args.drop(2).joinToString(" "))) {
                    save()
                    reply("Path named")
                } else if (sub == "undo" && routes.undoPath(here.name)) {
                    save()
                    reply("Removed the last path")
                } else reply("Path key on start and end blocks, then /fpomni dbw path name <name> (or path undo)")
                "undo" -> reply(if (routes.undo(here.name)) "Removed the last mark".also { save() } else "Nothing to undo here")
                "clear" -> {
                    routes.clear(here.name)
                    save()
                    reply("Cleared ${here.name}")
                }
                else -> reply("Room: ${here.name}. Use name, path, record, undo, clear, list or export")
            }
        }
    }
}
