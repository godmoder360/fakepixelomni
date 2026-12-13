package com.godmoder360.fpomni.core

import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import net.minecraft.client.Minecraft

/** On-screen banners with optional sound; every feature uses this to alert the player. */
object Notifications {
    private class Banner(val text: String, val until: Long)

    private val banners = ArrayList<Banner>()

    fun show(text: String, seconds: Int = 4, sound: String? = "alert") {
        banners.add(Banner(text, System.currentTimeMillis() + seconds * 1000L))
        if (banners.size > 5) banners.removeAt(0)
        if (sound != null) Minecraft.getMinecraft().thePlayer?.playSound("fpomni:$sound", 1f, 1f)
    }

    fun register() {
        HudManager.add(object : HudElement("notifications", "Notifications", 0.5f, 0.2f) {
            private fun lines(editing: Boolean): List<String> {
                banners.removeAll { it.until < System.currentTimeMillis() }
                return if (editing && banners.isEmpty()) listOf("§eNotification preview") else banners.map { it.text }
            }

            override fun visible() = lines(false).isNotEmpty()
            override fun width(editing: Boolean) = 16 + (lines(editing).maxOfOrNull { Render.width(it) } ?: 0)
            override fun height(editing: Boolean) = 12 * lines(editing).size.coerceAtLeast(1)

            override fun draw(editing: Boolean) {
                lines(editing).forEachIndexed { i, line ->
                    Render.icon("bell", 0, i * 12, 10)
                    Render.text(line, 14, i * 12 + 1)
                }
            }
        })
    }
}
