package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.SkyBlockState

object HealthModule : Module("low_health", "Low Health Warning", Category.GENERAL, "Sound and banner when your health drops low") {
    private val percent = setting(Slider("percent", "Warn below %", "Health level that triggers the warning", 30.0, 5.0, 80.0, 5.0))
    private var low = false

    override fun register() {
        on<ChatLineEvent> { e ->
            if (!e.actionBar || !SkyBlockState.inSkyBlock) return@on
            val health = Parsers.health(e.plain) ?: return@on
            val limit = percent.value / 100
            if (health < limit && !low) {
                low = true
                Notifications.show("§c§lLOW HEALTH!", 2)
            } else if (health > limit + 0.1) low = false
        }
    }
}
