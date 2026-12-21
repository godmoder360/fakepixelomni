package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.config.Keybind
import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import net.minecraft.client.Minecraft
import net.minecraftforge.fml.common.gameevent.TickEvent
import org.lwjgl.input.Keyboard

object ZoomModule : Module("zoom", "Zoom", Category.GENERAL, "Hold a key to zoom in") {
    private val key = setting(Keybind("key", "Zoom key", "Hold to zoom", Keyboard.KEY_C))
    private val fov = setting(Slider("fov", "Zoomed field of view", "Smaller zooms in more", 30.0, 10.0, 60.0, 5.0))

    private var normal: Float? = null

    override fun register() {
        on<TickEvent.ClientTickEvent> {
            val mc = Minecraft.getMinecraft()
            val settings = mc.gameSettings
            val saved = normal
            val zooming = mc.currentScreen == null && key.value != 0 && Keyboard.isKeyDown(key.value)
            if (zooming && saved == null) {
                normal = settings.fovSetting
                settings.fovSetting = fov.value.toFloat()
            } else if (zooming) {
                settings.fovSetting = fov.value.toFloat()
            } else if (saved != null) {
                settings.fovSetting = saved
                normal = null
            }
        }
    }
}
