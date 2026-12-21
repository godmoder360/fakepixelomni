package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.SkyBlockState
import net.minecraft.client.Minecraft
import net.minecraft.entity.boss.IBossDisplayData
import net.minecraft.entity.item.EntityArmorStand
import net.minecraftforge.client.event.RenderLivingEvent

/** Skips drawing far-away things. Off by default, because it changes what you see. */
object PerformanceModule : Module("fps", "FPS Saver", Category.GENERAL, "Stops drawing far mobs, players and name tags", false) {
    private val mobs = setting(Slider("mobs", "Mob distance", "Mobs and players further than this are not drawn", 32.0, 8.0, 96.0, 4.0))
    private val tags = setting(Slider("tags", "Name tag distance", "Floating text further than this is not drawn", 40.0, 8.0, 96.0, 4.0))
    private val dungeons = setting(Toggle("dungeons", "Also in dungeons", "Leave off if you rely on seeing far mobs", false))

    private val adaptive = setting(Toggle("adaptive", "Tighten when slow", "Draw even less while your FPS is below the target", true))
    private val target = setting(Slider("target", "FPS target", "Below this, the distances shrink to 60%", 30.0, 10.0, 60.0, 5.0))

    override fun register() {
        on<RenderLivingEvent.Pre<*>> { e ->
            val player = Minecraft.getMinecraft().thePlayer ?: return@on
            val entity = e.entity
            if (entity === player || entity is IBossDisplayData || !SkyBlockState.inSkyBlock) return@on
            if (!dungeons.value && SkyBlockState.location.contains("Catacombs")) return@on
            val base = if (entity is EntityArmorStand) tags.value else mobs.value
            val limit = if (adaptive.value && Minecraft.getDebugFPS() < target.value) base * 0.6 else base
            if (player.getDistanceSqToEntity(entity) > limit * limit) e.isCanceled = true
        }
    }
}
