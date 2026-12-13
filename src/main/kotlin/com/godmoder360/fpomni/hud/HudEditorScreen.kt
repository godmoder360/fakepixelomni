package com.godmoder360.fpomni.hud

import com.godmoder360.fpomni.config.ConfigManager
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

/**
 * Drag to move, scroll to resize, right-click to reset, arrows to nudge,
 * G toggles the grid, hold Shift to move freely.
 */
class HudEditorScreen(private val parent: GuiScreen?) : GuiScreen() {
    private var dragging: HudElement? = null
    private var selected: HudElement? = null
    private var grabX = 0
    private var grabY = 0
    private var guideX: Int? = null
    private var guideY: Int? = null
    private var gridOn = true

    private class Box(val x: Int, val y: Int, val w: Int, val h: Int) {
        fun contains(px: Int, py: Int) = px >= x && py >= y && px < x + w && py < y + h
    }

    private fun box(e: HudElement): Box {
        val w = e.scaledWidth(true)
        val h = e.scaledHeight(true)
        return Box(HudLayout.toPixel(e.x, w, width), HudLayout.toPixel(e.y, h, height), w, h)
    }

    private fun shown() = HudManager.elements.filter { it.enabled() }
    private fun under(mx: Int, my: Int) = shown().lastOrNull { box(it).contains(mx, my) }

    private fun place(e: HudElement, px: Int, py: Int) {
        val b = box(e)
        e.x = HudLayout.toFraction(px, b.w, width)
        e.y = HudLayout.toFraction(py, b.h, height)
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        Render.rect(0, 0, width, height, 0x80000000.toInt())
        if (gridOn) {
            for (gx in 0 until width step GRID * 4) Render.rect(gx, 0, 1, height, 0x18FFFFFF)
            for (gy in 0 until height step GRID * 4) Render.rect(0, gy, width, 1, 0x18FFFFFF)
        }
        for (e in shown()) {
            val b = box(e)
            Render.rect(b.x - 2, b.y - 2, b.w + 4, b.h + 4, 0x50101018)
            val color = if (e == selected) 0xFF55FFFF.toInt() else 0x60FFFFFF
            Render.outline(b.x - 2, b.y - 2, b.w + 4, b.h + 4, color)
            HudManager.render(e, width, height, true)
        }
        guideX?.let { Render.rect(it.coerceAtMost(width - 1), 0, 1, height, 0xC0FF55FF.toInt()) }
        guideY?.let { Render.rect(0, it.coerceAtMost(height - 1), width, 1, 0xC0FF55FF.toInt()) }

        val help = "Drag: move | Scroll: size | Right-click: reset | G: grid | Shift: no snap"
        Render.text(help, (width - Render.width(help)) / 2, height - 24)
        (under(mouseX, mouseY) ?: selected)?.let { Render.text(it.title, mouseX + 8, mouseY - 10, 0xFF55FFFF.toInt()) }
        super.drawScreen(mouseX, mouseY, partialTicks)
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        val e = under(mouseX, mouseY)
        selected = e
        if (e == null) return
        if (mouseButton == 1) {
            e.resetPosition()
        } else if (mouseButton == 0) {
            val b = box(e)
            dragging = e
            grabX = mouseX - b.x
            grabY = mouseY - b.y
        }
    }

    override fun mouseClickMove(mouseX: Int, mouseY: Int, clickedMouseButton: Int, timeSinceLastClick: Long) {
        val e = dragging ?: return
        val me = box(e)
        var px = mouseX - grabX
        var py = mouseY - grabY
        guideX = null
        guideY = null
        if (!isShiftKeyDown()) {
            val others = shown().filter { it != e }.map { box(it) }
            val xs = listOf(0, width / 2, width) + others.flatMap { listOf(it.x, it.x + it.w) }
            val ys = listOf(0, height / 2, height) + others.flatMap { listOf(it.y, it.y + it.h) }
            val grid = if (gridOn) GRID else 0
            val sx = HudLayout.snap(px, me.w, width, xs, SNAP, grid)
            val sy = HudLayout.snap(py, me.h, height, ys, SNAP, grid)
            px = sx.position
            py = sy.position
            guideX = sx.guide
            guideY = sy.guide
        }
        place(e, px, py)
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        dragging = null
        guideX = null
        guideY = null
    }

    override fun handleMouseInput() {
        super.handleMouseInput()
        val wheel = Mouse.getEventDWheel()
        if (wheel == 0) return
        val mx = Mouse.getEventX() * width / mc.displayWidth
        val my = height - Mouse.getEventY() * height / mc.displayHeight - 1
        val e = under(mx, my) ?: selected ?: return
        e.scale = (e.scale + if (wheel > 0) 0.1f else -0.1f).coerceIn(HudManager.MIN_SCALE, HudManager.MAX_SCALE)
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent)
            return
        }
        if (keyCode == Keyboard.KEY_G) gridOn = !gridOn
        val e = selected ?: return
        val b = box(e)
        when (keyCode) {
            Keyboard.KEY_LEFT -> place(e, b.x - 1, b.y)
            Keyboard.KEY_RIGHT -> place(e, b.x + 1, b.y)
            Keyboard.KEY_UP -> place(e, b.x, b.y - 1)
            Keyboard.KEY_DOWN -> place(e, b.x, b.y + 1)
        }
    }

    override fun onGuiClosed() = ConfigManager.save()

    override fun doesGuiPauseGame() = false

    private companion object {
        const val GRID = 5
        const val SNAP = 4
    }
}
