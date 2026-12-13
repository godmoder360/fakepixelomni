package com.godmoder360.fpomni.gui

import com.godmoder360.fpomni.hud.Render
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager

/** A text box drawn beside an open chest GUI. */
object Panel {
    fun beside(lines: List<String>, right: Boolean = false) {
        if (lines.isEmpty()) return
        val screen = ScaledResolution(Minecraft.getMinecraft())
        val w = lines.maxOf { Render.width(it) } + 10
        val h = lines.size * 10 + 8
        val x = if (right) (screen.scaledWidth + CHEST_WIDTH) / 2 + 4 else (screen.scaledWidth - CHEST_WIDTH) / 2 - w - 4
        val clamped = x.coerceIn(0, (screen.scaledWidth - w).coerceAtLeast(0))
        val y = ((screen.scaledHeight - h) / 2).coerceAtLeast(0)
        GlStateManager.disableLighting()
        GlStateManager.disableDepth()
        Render.rect(clamped, y, w, h, 0xE0121218.toInt())
        Render.outline(clamped, y, w, h, ClickGuiModule.accent.value)
        lines.forEachIndexed { i, line -> Render.text(line, clamped + 5, y + 5 + i * 10) }
        GlStateManager.enableDepth()
    }

    private const val CHEST_WIDTH = 176
}
