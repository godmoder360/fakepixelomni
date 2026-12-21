package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.render.WorldRender
import net.minecraft.client.Minecraft
import net.minecraft.util.AxisAlignedBB
import net.minecraftforge.client.event.RenderWorldLastEvent
import net.minecraftforge.event.world.WorldEvent

object CoordsModule : Module("chat_coords", "Chat Coordinate Waypoints", Category.SOCIAL, "Shows a waypoint when someone posts coordinates in chat") {
    private val seconds = setting(Slider("seconds", "Keep for (s)", "How long a waypoint stays", 90.0, 15.0, 600.0, 15.0))

    private class Point(val x: Int, val y: Int, val z: Int, val from: String, val until: Long)

    private val points = ArrayList<Point>()

    private fun add(line: String) {
        val (x, y, z) = Parsers.coords(line) ?: return
        // The name is whatever stands before the first colon, unless that is the "x:" itself.
        val head = line.substringBefore(": ").trim()
        val from = if (head.lowercase().endsWith("x")) "" else head.substringAfterLast(' ').take(16)
        points.removeAll { it.x == x && it.y == y && it.z == z }
        points.add(Point(x, y, z, from, System.currentTimeMillis() + (seconds.value * 1000).toLong()))
        if (points.size > 5) points.removeAt(0)
    }

    private fun draw(partial: Float) {
        val player = Minecraft.getMinecraft().thePlayer ?: return
        val now = System.currentTimeMillis()
        points.removeAll { it.until < now }
        val iterator = points.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            val dx = p.x + 0.5 - player.posX
            val dy = p.y - player.posY
            val dz = p.z + 0.5 - player.posZ
            val distance = Math.sqrt(dx * dx + dy * dy + dz * dz)
            if (distance < 4) {
                iterator.remove()
                continue
            }
            val x = p.x.toDouble()
            val y = p.y.toDouble()
            val z = p.z.toDouble()
            WorldRender.box(AxisAlignedBB(x, y, z, x + 1, y + 1, z + 1), 0xFF55FF55.toInt(), partial)
            // A tall thin box stands in for a beam, so far points are easy to find.
            WorldRender.box(AxisAlignedBB(x + 0.45, y + 1, z + 0.45, x + 0.55, y + 60, z + 0.55), 0x8855FF55.toInt(), partial)
            WorldRender.label("§a${p.from} §f${distance.toInt()}m", x + 0.5, y + 2.0, z + 0.5, partial)
        }
    }

    override fun register() {
        on<ChatLineEvent> { e -> if (!e.actionBar && SkyBlockState.inSkyBlock) add(e.plain) }
        on<RenderWorldLastEvent> { draw(it.partialTicks) }
        on<WorldEvent.Load> { points.clear() }
        Commands.register("coords", "/fpomni coords [all|clear] - send your position to party or public chat") { args, reply ->
            val player = Minecraft.getMinecraft().thePlayer
            if (args.firstOrNull() == "clear") {
                points.clear()
                reply("Cleared chat waypoints")
            } else if (player != null) {
                val text = "x: ${Math.floor(player.posX).toInt()}, y: ${Math.floor(player.posY).toInt()}, z: ${Math.floor(player.posZ).toInt()}"
                // Party chat unless "all" is asked for, so a position is never made public by accident.
                player.sendChatMessage(if (args.firstOrNull() == "all") text else "/pc $text")
            } else Notifications.show("Join a world first", 2)
        }
    }
}
