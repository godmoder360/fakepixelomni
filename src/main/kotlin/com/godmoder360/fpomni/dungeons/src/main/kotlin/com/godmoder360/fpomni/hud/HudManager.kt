package com.godmoder360.fpomni.hud

import com.godmoder360.fpomni.config.obj
import com.godmoder360.fpomni.core.Bus
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraftforge.client.event.RenderGameOverlayEvent

object HudManager {
    private val list = ArrayList<HudElement>()
    val elements: List<HudElement> get() = list
    /** Kept so layouts of elements that are not registered this session survive a save. */
    private var saved = JsonObject()
    var globalScale: () -> Float = { 1f }
    var backgroundAlpha: () -> Int = { 0 }

    fun add(element: HudElement) {
        require(list.none { it.id == element.id }) { "Duplicate HUD id ${element.id}" }
        list.add(element)
    }

    fun register() {
        Bus.on<RenderGameOverlayEvent.Post>("hud") {
            val mc = Minecraft.getMinecraft()
            if (mc.currentScreen is HudEditorScreen || mc.gameSettings.showDebugInfo) return@on
            val screen = ScaledResolution(mc)
            for (e in list) {
                if (e.enabled() && e.visible()) render(e, screen.scaledWidth, screen.scaledHeight, false)
            }
        }
    }

    fun render(e: HudElement, screenW: Int, screenH: Int, editing: Boolean) {
        GlStateManager.pushMatrix()
        GlStateManager.translate(
            HudLayout.toPixel(e.x, e.scaledWidth(editing), screenW).toFloat(),
            HudLayout.toPixel(e.y, e.scaledHeight(editing), screenH).toFloat(),
            0f
        )
        GlStateManager.scale(e.effectiveScale, e.effectiveScale, 1f)
        val alpha = backgroundAlpha()
        if (!editing && alpha > 0) Render.rect(-2, -2, e.width(false) + 4, e.height(false) + 4, alpha shl 24)
        e.draw(editing)
        GlStateManager.color(1f, 1f, 1f, 1f)
        GlStateManager.popMatrix()
    }

    fun load(json: JsonObject) {
        saved = json
        for (e in list) {
            val o = json.obj(e.id)
            fun number(key: String, fallback: Float) = try {
                o.get(key)?.asFloat?.takeIf { !it.isNaN() } ?: fallback
            } catch (ex: RuntimeException) {
                fallback
            }
            e.x = number("x", e.defaultX).coerceIn(0f, 1f)
            e.y = number("y", e.defaultY).coerceIn(0f, 1f)
            e.scale = number("scale", 1f).coerceIn(MIN_SCALE, MAX_SCALE)
        }
    }

    fun save(): JsonObject {
        for (e in list) {
            val o = JsonObject()
            o.add("x", JsonPrimitive(e.x))
            o.add("y", JsonPrimitive(e.y))
            o.add("scale", JsonPrimitive(e.scale))
            saved.add(e.id, o)
        }
        return saved
    }

    const val MIN_SCALE = 0.5f
    const val MAX_SCALE = 3f
}
