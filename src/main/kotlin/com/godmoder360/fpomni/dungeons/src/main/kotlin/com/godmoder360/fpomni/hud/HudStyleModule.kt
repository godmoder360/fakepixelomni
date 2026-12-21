package com.godmoder360.fpomni.hud

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module

object HudStyleModule : Module("hud_style", "HUD Style", Category.GENERAL, "Size and background of every HUD element") {
    private val size = setting(Slider("size", "Overall size", "Multiplies the size of every HUD element", 1.0, 0.5, 2.0, 0.1))
    private val background = setting(Slider("background", "Background %", "Dark box behind HUD text (0 = none)", 0.0, 0.0, 80.0, 5.0))

    override fun register() {
        HudManager.globalScale = { if (enabled.value) size.value.toFloat() else 1f }
        HudManager.backgroundAlpha = { if (enabled.value) (background.value * 2.55).toInt() else 0 }
    }
}
