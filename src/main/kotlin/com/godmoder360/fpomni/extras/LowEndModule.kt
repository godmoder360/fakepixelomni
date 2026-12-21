package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.data.GameData
import com.google.gson.JsonObject
import net.minecraft.client.Minecraft
import net.minecraftforge.fml.common.gameevent.TickEvent
import org.lwjgl.opengl.Display
import java.io.File

/**
 * For slow computers: `/fpomni lowend on` lowers the video settings in one go and remembers your
 * old ones (`lowend off` puts them back). The game also runs slower while its window is not focused.
 */
object LowEndModule : Module("lowend", "Low-End Mode", Category.GENERAL, "Lower video settings with /fpomni lowend, and slow the game while tabbed out") {
    private val slow = setting(Toggle("slow", "Slow down when tabbed out", "Lower the frame limit while the game window is not focused", true))
    private val slowFps = setting(Slider("slowFps", "Tabbed-out FPS", "Frame limit while not focused", 15.0, 5.0, 60.0, 5.0))
    private val distance = setting(Slider("distance", "Render distance", "Chunks used by /fpomni lowend on", 6.0, 2.0, 16.0, 1.0))

    private var normalLimit: Int? = null

    private fun backup() = File(GameData.configDir, "lowend_backup.json")

    private fun apply(reply: (String) -> Unit) {
        val mc = Minecraft.getMinecraft()
        val s = mc.gameSettings
        // Keep the first backup, so running "on" twice never loses your real settings.
        if (!backup().exists()) {
            val old = JsonObject()
            old.addProperty("distance", s.renderDistanceChunks)
            old.addProperty("particles", s.particleSetting)
            old.addProperty("clouds", s.clouds)
            old.addProperty("fancy", s.fancyGraphics)
            old.addProperty("light", s.ambientOcclusion)
            old.addProperty("shadows", s.entityShadows)
            JsonStore.write(backup(), JsonStore.render(old))
        }
        // Never raise a value that is already lower than the preset.
        s.renderDistanceChunks = Math.min(s.renderDistanceChunks, distance.value.toInt())
        s.particleSetting = 2
        s.clouds = false
        s.fancyGraphics = false
        s.ambientOcclusion = 0
        s.entityShadows = false
        s.saveOptions()
        mc.renderGlobal.loadRenderers()
        reply("Low-end settings applied: render distance ${s.renderDistanceChunks}, minimal particles, no clouds, fast graphics, no smooth lighting, no shadows")
    }

    private fun restore(reply: (String) -> Unit) {
        if (!backup().exists()) return reply("Nothing to restore")
        val old = JsonStore.read(backup())
        val mc = Minecraft.getMinecraft()
        val s = mc.gameSettings
        old.get("distance")?.let { s.renderDistanceChunks = it.asInt }
        old.get("particles")?.let { s.particleSetting = it.asInt }
        old.get("clouds")?.let { s.clouds = it.asBoolean }
        old.get("fancy")?.let { s.fancyGraphics = it.asBoolean }
        old.get("light")?.let { s.ambientOcclusion = it.asInt }
        old.get("shadows")?.let { s.entityShadows = it.asBoolean }
        s.saveOptions()
        mc.renderGlobal.loadRenderers()
        backup().delete()
        reply("Your video settings are back")
    }

    private fun tick() {
        val s = Minecraft.getMinecraft().gameSettings
        val focused = !slow.value || Display.isActive()
        val saved = normalLimit
        if (!focused && saved == null && s.limitFramerate > slowFps.value.toInt()) {
            normalLimit = s.limitFramerate
            s.limitFramerate = slowFps.value.toInt()
        } else if (focused && saved != null) {
            s.limitFramerate = saved
            normalLimit = null
        }
    }

    override fun register() {
        on<TickEvent.ClientTickEvent> { tick() }
        Commands.register("lowend", "/fpomni lowend on|off|status - low video settings for slow computers") { args, reply ->
            when (args.firstOrNull()?.lowercase()) {
                "on" -> apply(reply)
                "off" -> restore(reply)
                else -> {
                    val s = Minecraft.getMinecraft().gameSettings
                    reply("Render distance ${s.renderDistanceChunks}, particles ${listOf("all", "decreased", "minimal").getOrElse(s.particleSetting) { "?" }}, clouds ${if (s.clouds) "on" else "off"}")
                    reply("Graphics ${if (s.fancyGraphics) "fancy" else "fast"}, smooth lighting ${if (s.ambientOcclusion > 0) "on" else "off"}, shadows ${if (s.entityShadows) "on" else "off"}")
                    reply("Use /fpomni lowend on or off. Also try the FPS Saver module")
                }
            }
        }
    }
}
