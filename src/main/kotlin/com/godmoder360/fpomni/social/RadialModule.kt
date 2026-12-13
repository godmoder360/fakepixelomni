package com.godmoder360.fpomni.social

import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.config.Keybind
import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.gui.ClickGuiModule
import com.godmoder360.fpomni.hud.Render
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.renderer.GlStateManager
import net.minecraftforge.client.ClientCommandHandler
import net.minecraftforge.fml.common.gameevent.InputEvent
import org.lwjgl.input.Keyboard
import org.lwjgl.opengl.GL11
import java.io.File

object RadialModule : Module("radial_wheel", "Radial Wheel", Category.SOCIAL, "Hold a key, point, release: warps and menus") {
    private val key = setting(Keybind("key", "Hold key", "Keep held to show the wheel", Keyboard.KEY_G))
    private val radius = setting(Slider("radius", "Size", "Wheel radius", 90.0, 60.0, 140.0, 5.0))

    private val DEFAULTS = listOf(
        "Dungeon Hub" to "/warp dh", "Nucleus" to "/warp cn", "Crimson Isle" to "/warp isle", "Garden" to "/warp garden",
        "SkyBlock Menu" to "/sbmenu", "Pets" to "/pets", "Wardrobe" to "/wardrobe", "Storage" to "/storage"
    )

    override fun register() {
        on<InputEvent.KeyInputEvent> {
            val mc = Minecraft.getMinecraft()
            if (key.value != 0 && mc.currentScreen == null && SkyBlockState.inSkyBlock &&
                Keyboard.getEventKeyState() && Keyboard.getEventKey() == key.value
            ) mc.displayGuiScreen(Wheel(entries()))
        }
        Commands.register("wheel", "/fpomni wheel [reload] - where to edit wheel entries") { _, reply ->
            entries()
            reply("Edit ${file().path} (\"label\": \"/command\"); changes apply on next open")
        }
    }

    private fun file() = File(GameData.configDir, "wheel.json")

    private fun entries(): List<Pair<String, String>> {
        val file = file()
        if (!file.exists()) {
            val o = JsonObject()
            DEFAULTS.forEach { o.add(it.first, JsonPrimitive(it.second)) }
            JsonStore.write(file, JsonStore.render(o))
        }
        val read = JsonStore.read(file).entrySet()
            .filter { it.value.isJsonPrimitive }.map { it.key to it.value.asString }.take(12)
        return read.ifEmpty { DEFAULTS }
    }

    private fun run(command: String) {
        val player = Minecraft.getMinecraft().thePlayer ?: return
        // Client commands (from any mod) run locally; everything else goes to the server.
        if (ClientCommandHandler.instance.executeCommand(player, command) == 0) player.sendChatMessage(command)
    }

    private class Wheel(private val entries: List<Pair<String, String>>) : GuiScreen() {
        private var hovered = -1

        override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
            val cx = width / 2
            val cy = height / 2
            val outer = radius.value
            val inner = outer * 0.35
            hovered = RadialMath.sector((mouseX - cx).toDouble(), (mouseY - cy).toDouble(), entries.size, inner)
            for (i in entries.indices) {
                val color = if (i == hovered) (ClickGuiModule.accent.value and 0xFFFFFF) or 0xC0000000.toInt() else 0xB0101018.toInt()
                slice(cx.toDouble(), cy.toDouble(), inner, outer, i, color)
            }
            val labelAt = outer * 0.68
            entries.forEachIndexed { i, (label, _) ->
                val a = 2 * Math.PI * i / entries.size
                val x = cx + Math.sin(a) * labelAt
                val y = cy - Math.cos(a) * labelAt
                Render.text(label, x.toInt() - Render.width(label) / 2, y.toInt() - 4)
            }
            entries.getOrNull(hovered)?.let { Render.text(it.second, cx - Render.width(it.second) / 2, cy + outer.toInt() + 8) }

            if (!Keyboard.isKeyDown(key.value)) {
                val choice = entries.getOrNull(hovered)
                mc.displayGuiScreen(null)
                if (choice != null) run(choice.second)
            }
        }

        private fun slice(cx: Double, cy: Double, inner: Double, outer: Double, index: Int, color: Int) {
            val width = 2 * Math.PI / entries.size
            val start = index * width - width / 2 + 0.015
            val sweep = width - 0.03
            GlStateManager.disableTexture2D()
            GlStateManager.enableBlend()
            GlStateManager.disableCull()
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0)
            GlStateManager.color(
                (color shr 16 and 255) / 255f, (color shr 8 and 255) / 255f, (color and 255) / 255f, (color ushr 24) / 255f
            )
            GL11.glBegin(GL11.GL_QUAD_STRIP)
            for (step in 0..16) {
                val a = start + sweep * step / 16
                GL11.glVertex2d(cx + Math.sin(a) * outer, cy - Math.cos(a) * outer)
                GL11.glVertex2d(cx + Math.sin(a) * inner, cy - Math.cos(a) * inner)
            }
            GL11.glEnd()
            GlStateManager.enableCull()
            GlStateManager.enableTexture2D()
            GlStateManager.color(1f, 1f, 1f, 1f)
        }

        override fun doesGuiPauseGame() = false
    }
}
