package com.godmoder360.fpomni.dungeons

import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiTextField
import org.lwjgl.input.Keyboard

/** One text box: Enter saves, Esc cancels. */
class NameScreen(private val current: String, private val done: (String) -> Unit) : GuiScreen() {
    private lateinit var field: GuiTextField

    override fun initGui() {
        Keyboard.enableRepeatEvents(true)
        field = GuiTextField(0, fontRendererObj, width / 2 - 100, height / 2 - 10, 200, 20)
        field.maxStringLength = 32
        field.text = current
        field.isFocused = true
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            done(field.text.trim())
            mc.displayGuiScreen(null)
        } else if (keyCode == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(null)
        else field.textboxKeyTyped(typedChar, keyCode)
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        drawCenteredString(fontRendererObj, "Waypoint name (Enter to save)", width / 2, height / 2 - 26, -1)
        field.drawTextBox()
    }

    override fun onGuiClosed() = Keyboard.enableRepeatEvents(false)

    override fun doesGuiPauseGame() = false
}
