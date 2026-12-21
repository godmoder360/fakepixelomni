package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import net.minecraft.client.Minecraft
import java.text.SimpleDateFormat
import java.util.Date

object InfoHudModule : Module("info", "Position & Clock", Category.GENERAL, "Your coordinates, facing direction and the real time") {
    private val coords = setting(Toggle("coords", "Coordinates", "X, Y and Z", true))
    private val facing = setting(Toggle("facing", "Facing", "Compass direction you are looking", true))
    private val clock = setting(Toggle("clock", "Real time clock", "Your computer's time", true))
    private val hours24 = setting(Toggle("hours24", "24-hour clock", "Off shows AM and PM", false))

    private val DIRECTIONS = arrayOf("South", "West", "North", "East")

    /** Yaw 0 looks south and turns clockwise: 90 is west, 180 north, 270 east. */
    fun direction(yaw: Float): String {
        val turn = ((yaw % 360f) + 360f) % 360f
        return DIRECTIONS[((turn + 45f) / 90f).toInt() % 4]
    }

    private fun lines(editing: Boolean): List<String> {
        val player = Minecraft.getMinecraft().thePlayer
        val out = ArrayList<String>()
        if (coords.value) {
            out.add(if (player == null) "§7XYZ §f100 64 -200" else "§7XYZ §f${Math.floor(player.posX).toInt()} ${Math.floor(player.posY).toInt()} ${Math.floor(player.posZ).toInt()}")
        }
        if (facing.value) out.add("§7Facing §f${if (player == null) "North" else direction(player.rotationYaw)}")
        if (clock.value) out.add("§7Time §f${SimpleDateFormat(if (hours24.value) "HH:mm" else "h:mm a").format(Date())}")
        return out
    }

    override fun register() {
        HudManager.add(object : HudElement("info", "Position & clock", 0.01f, 0.4f) {
            override fun enabled() = this@InfoHudModule.enabled.value
            override fun visible() = lines(false).isNotEmpty()
            override fun width(editing: Boolean) = lines(editing).maxOfOrNull { Render.width(it) } ?: 0
            override fun height(editing: Boolean) = 10 * lines(editing).size
            override fun draw(editing: Boolean) {
                lines(editing).forEachIndexed { i, s -> Render.text(s, 0, i * 10) }
            }
        })
    }
}
