package com.godmoder360.fpomni.gui

import com.godmoder360.fpomni.hud.Render
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

/** Scrollable list used by the crafting tree and accessory screens. */
abstract class ListScreen(private val parent: GuiScreen?) : GuiScreen() {
    class Row(val text: String, val indent: Int = 0, val click: (() -> Unit)? = null)

    private var scroll = 0
    private var shown: List<Row> = emptyList()

    abstract fun heading(): String
    abstract fun rows(): List<Row>
    open fun hint(): String = "Scroll: move | Esc: close"
    open fun key(keyCode: Int, typed: Char) {}

    private var cache: List<Row>? = null

    /** Call after anything that changes what [rows] returns. */
    fun refresh() {
        cache = null
    }

    private val panelWidth get() = (width - 40).coerceAtMost(360)
    private val left get() = (width - panelWidth) / 2
    private val visible get() = ((height - 70) / ROW).coerceAtLeast(1)

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        shown = cache ?: rows().also { cache = it }
        scroll = scroll.coerceIn(0, (shown.size - visible).coerceAtLeast(0))
        Render.rect(0, 0, width, height, 0x90000000.toInt())
        Render.rect(left, 14, panelWidth, height - 28, 0xF0121218.toInt())
        Render.rect(left, 14, panelWidth, 2, ClickGuiModule.accent.value)
        Render.text(heading(), left + 8, 22, ClickGuiModule.accent.value)
        for (i in 0 until minOf(visible, shown.size - scroll)) {
            val row = shown[scroll + i]
            val y = 38 + i * ROW
            if (row.click != null && mouseY >= y && mouseY < y + ROW && mouseX >= left && mouseX < left + panelWidth) {
                Render.rect(left, y, panelWidth, ROW, 0x20FFFFFF)
            }
            Render.text(row.text, left + 8 + row.indent * 10, y + 2)
        }
        Render.text(hint(), left + 8, height - 26, 0xFF8A8A99.toInt())
        super.drawScreen(mouseX, mouseY, partialTicks)
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton != 0 || mouseX < left || mouseX >= left + panelWidth || mouseY < 38) return
        val index = (mouseY - 38) / ROW
        if (index >= visible) return
        shown.getOrNull(scroll + index)?.click?.let {
            it()
            refresh()
        }
    }

    override fun handleMouseInput() {
        super.handleMouseInput()
        val wheel = Mouse.getEventDWheel()
        if (wheel != 0) scroll -= Integer.signum(wheel) * 3
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent)
        else {
            key(keyCode, typedChar)
            refresh()
        }
    }

    override fun doesGuiPauseGame() = false

    private companion object {
        const val ROW = 12
    }
}
