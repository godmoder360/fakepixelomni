package com.godmoder360.fpomni.dungeons

import com.godmoder360.fpomni.config.ConfigManager
import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.config.Keybind
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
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
    private var recording = false
    private val hit = HashMap<BlockPos, Long>()

    private fun file() = File(GameData.configDir, "dungeonbreaker.json")

    private fun save() = ConfigManager.writer.write(file(), routes.data)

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
            if (numbers.value) WorldRender.label("§6${i + 1}", x + 0.5, y + 1.2, z + 0.5, partial)
        }
    }

    override fun register() {
        on<InputEvent.KeyInputEvent> {
            if (key.value != 0 && Minecraft.getMinecraft().currentScreen == null &&
                Keyboard.getEventKeyState() && Keyboard.getEventKey() == key.value &&
                AetheriaRooms.current() != null
            ) toggleLookedAt()
        }
        on<TickEvent.ClientTickEvent> { if (recording) watchBreaking() }
        on<RenderWorldLastEvent> { draw(it.partialTicks) }
        on<WorldEvent.Load> {
            recording = false
            hit.clear()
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
                else -> reply("Room: ${here?.name ?: "not identified"}. Use record, undo, clear or list")
            }
        }
    }
}
