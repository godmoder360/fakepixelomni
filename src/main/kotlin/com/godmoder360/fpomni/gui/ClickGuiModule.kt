package com.godmoder360.fpomni.gui

import com.godmoder360.fpomni.config.ColorSetting
import com.godmoder360.fpomni.config.Keybind
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import net.minecraft.client.Minecraft
import net.minecraftforge.fml.common.gameevent.InputEvent
import org.lwjgl.input.Keyboard

object ClickGuiModule : Module("click_gui", "Click GUI", Category.GENERAL, "Menu appearance and hotkey") {
    private val openKey = setting(Keybind("key", "Open menu", "Key that opens this menu", Keyboard.KEY_RSHIFT))
    val accent = setting(ColorSetting("accent", "Accent colour", "Highlight colour of the menu", 0xFF4FA8FF.toInt()))

    override fun register() {
        // Subscribed directly, not through on(), so the menu cannot be locked out by its own switch.
        com.godmoder360.fpomni.core.Bus.on<InputEvent.KeyInputEvent>(id) {
            val mc = Minecraft.getMinecraft()
            if (openKey.value != 0 && mc.currentScreen == null && Keyboard.getEventKeyState() &&
                Keyboard.getEventKey() == openKey.value
            ) {
                mc.displayGuiScreen(ClickGuiScreen())
            }
        }
    }
}
