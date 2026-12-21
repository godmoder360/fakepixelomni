package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.Resets
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import com.godmoder360.fpomni.inventory.ItemReader
import net.minecraft.client.Minecraft

/** FPS and ping, plus an arrow counter that warns when you are about to run out. */
object StatusModule : Module("status", "Ping, FPS & Arrows", Category.GENERAL, "FPS and ping display, and an arrow count for bows") {
    private val showFps = setting(Toggle("fps", "Show FPS", "Frames per second", true))
    private val showPing = setting(Toggle("ping", "Show ping", "Your latency to the server", true))
    private val arrows = setting(Toggle("arrows", "Arrow counter", "Arrows in your inventory while holding a bow", true))
    private val warnBelow = setting(Slider("warn", "Low arrows below", "Warn under this many arrows (0 = off)", 64.0, 0.0, 640.0, 32.0))

    private var arrowCount = 0
    private var holdingBow = false
    private var warned = false

    private fun isArrow(id: String) = id == "ARROW" || id.endsWith("_ARROW")
    private fun isBow(id: String) = id == "BOW" || id.endsWith("BOW") || id == "TERMINATOR"

    private fun ping(): Int? {
        val player = Minecraft.getMinecraft().thePlayer ?: return null
        val ms = player.sendQueue.getPlayerInfo(player.uniqueID)?.responseTime ?: return null
        return ms.takeIf { it > 0 }
    }

    private fun lines(editing: Boolean): List<String> {
        val out = ArrayList<String>()
        val bits = ArrayList<String>()
        if (showFps.value) bits.add("§7FPS §f${Minecraft.getDebugFPS()}")
        if (showPing.value) bits.add("§7Ping §f${ping()?.let { "${it}ms" } ?: "-"}")
        if (bits.isNotEmpty()) out.add(bits.joinToString("  "))
        if (arrows.value && (holdingBow || editing)) {
            val color = if (warnBelow.value > 0 && arrowCount < warnBelow.value) "§c" else "§f"
            out.add("§7Arrows $color${if (editing) 320 else arrowCount}")
        }
        return out
    }

    override fun register() {
        Resets.register("arrows") { warned = false }
        on<SecondEvent> {
            val player = Minecraft.getMinecraft().thePlayer ?: return@on
            if (!SkyBlockState.inSkyBlock) return@on
            arrowCount = player.inventory.mainInventory.sumOf { s ->
                if (s != null && isArrow(ItemReader.id(s))) s.stackSize else 0
            }
            holdingBow = player.heldItem?.let { isBow(ItemReader.id(it)) } == true
            val limit = warnBelow.value
            if (holdingBow && limit > 0 && arrowCount < limit && !warned) {
                warned = true
                Notifications.show("§cLow on arrows: $arrowCount", 4)
            } else if (arrowCount >= limit) warned = false
        }
        HudManager.add(object : HudElement("status", "Ping, FPS & arrows", 0.01f, 0.3f) {
            override fun enabled() = this@StatusModule.enabled.value
            override fun visible() = lines(false).isNotEmpty()
            override fun width(editing: Boolean) = lines(editing).maxOfOrNull { Render.width(it) } ?: 0
            override fun height(editing: Boolean) = 10 * lines(editing).size
            override fun draw(editing: Boolean) {
                lines(editing).forEachIndexed { i, s -> Render.text(s, 0, i * 10) }
            }
        })
    }
}
