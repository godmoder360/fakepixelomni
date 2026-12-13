package com.godmoder360.fpomni.hud

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.util.ResourceLocation

/** Drawing helpers shared by HUD elements and screens. */
object Render {
    private val icons = HashMap<String, ResourceLocation>()
    private val font get() = Minecraft.getMinecraft().fontRendererObj

    fun width(s: String): Int = font.getStringWidth(s)

    fun text(s: String, x: Int, y: Int, color: Int = -1) {
        font.drawStringWithShadow(s, x.toFloat(), y.toFloat(), color)
    }

    fun rect(x: Int, y: Int, w: Int, h: Int, color: Int) = Gui.drawRect(x, y, x + w, y + h, color)

    fun outline(x: Int, y: Int, w: Int, h: Int, color: Int) {
        rect(x, y, w, 1, color)
        rect(x, y + h - 1, w, 1, color)
        rect(x, y, 1, h, color)
        rect(x + w - 1, y, 1, h, color)
    }

    /** Horizontal bar, used by buff and health displays. */
    fun bar(x: Int, y: Int, w: Int, h: Int, fraction: Float, color: Int) {
        rect(x, y, w, h, 0x90000000.toInt())
        rect(x, y, Math.round(w * fraction.coerceIn(0f, 1f)), h, color)
    }

    fun icon(name: String, x: Int, y: Int, size: Int) {
        GlStateManager.color(1f, 1f, 1f, 1f)
        GlStateManager.enableBlend()
        Minecraft.getMinecraft().textureManager.bindTexture(
            icons.getOrPut(name) { ResourceLocation("fpomni", "textures/hud/$name.png") }
        )
        Gui.drawModalRectWithCustomSizedTexture(x, y, 0f, 0f, size, size, size.toFloat(), size.toFloat())
    }
}
