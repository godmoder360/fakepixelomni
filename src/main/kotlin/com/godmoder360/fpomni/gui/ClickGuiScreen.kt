package com.godmoder360.fpomni.gui

import com.godmoder360.fpomni.config.*
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.ModuleManager
import com.godmoder360.fpomni.hud.HudEditorScreen
import com.godmoder360.fpomni.hud.Render
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.util.ChatAllowedCharacters
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse
import org.lwjgl.opengl.GL11
import java.awt.Color

/** Dark menu: category sidebar, search, expandable module cards. */
class ClickGuiScreen : GuiScreen() {
    /** A clickable area, rebuilt each frame so it always matches what is drawn. */
    private class Zone(
        val x: Int, val y: Int, val w: Int, val h: Int,
        val click: (mx: Int, my: Int, button: Int) -> Unit,
        val drag: ((mx: Int, my: Int) -> Unit)? = null
    ) {
        fun contains(px: Int, py: Int) = px >= x && py >= y && px < x + w && py < y + h
    }

    private val zones = ArrayList<Zone>()
    private var activeDrag: ((Int, Int) -> Unit)? = null
    private var category: Category? = null
    private var search = ""
    private var scroll = 0
    private var contentHeight = 0
    private val expanded = HashSet<String>()
    private var openColor: ColorSetting? = null
    private var listening: Keybind? = null
    private var hsb = floatArrayOf(0f, 0f, 0f)

    private var px = 0
    private var py = 0
    private var pw = 0
    private var ph = 0

    private val accent get() = ClickGuiModule.accent.value
    private val listTop get() = py + 30
    private val listHeight get() = ph - 36

    override fun initGui() {
        Keyboard.enableRepeatEvents(true)
        pw = (width - 40).coerceAtMost(460)
        ph = (height - 40).coerceAtMost(280)
        px = (width - pw) / 2
        py = (height - ph) / 2
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        zones.clear()
        Render.rect(0, 0, width, height, 0x70000000)
        Render.rect(px, py, pw, ph, 0xF0121218.toInt())
        Render.rect(px, py, SIDEBAR, ph, 0xFF1A1A23.toInt())
        Render.rect(px, py, pw, 2, accent)
        Render.text("FakepixelOmni", px + 10, py + 10, accent)
        drawSidebar(mouseX, mouseY)
        drawSearch()
        drawModules(mouseX, mouseY)
        super.drawScreen(mouseX, mouseY, partialTicks)
    }

    private fun drawSidebar(mx: Int, my: Int) {
        val entries = listOf<Category?>(null) + Category.values()
        entries.forEachIndexed { i, c ->
            val y = py + 28 + i * 18
            val hover = mx >= px && mx < px + SIDEBAR && my >= y && my < y + 18
            if (c == category) {
                Render.rect(px, y, SIDEBAR, 18, 0x30FFFFFF)
                Render.rect(px, y, 2, 18, accent)
            } else if (hover) Render.rect(px, y, SIDEBAR, 18, 0x18FFFFFF)
            Render.text(c?.title ?: "All", px + 10, y + 5, if (c == category) -1 else GREY)
            zones.add(Zone(px, y, SIDEBAR, 18, { _, _, _ -> category = c; scroll = 0 }))
        }
        val y = py + ph - 24
        Render.rect(px + 8, y, SIDEBAR - 16, 16, accent)
        Render.text("Edit HUD", px + (SIDEBAR - Render.width("Edit HUD")) / 2, y + 4)
        zones.add(Zone(px + 8, y, SIDEBAR - 16, 16, { _, _, _ -> mc.displayGuiScreen(HudEditorScreen(this)) }))
    }

    private fun drawSearch() {
        val x = px + SIDEBAR + 8
        val w = pw - SIDEBAR - 16
        Render.rect(x, py + 7, w, 17, 0xFF23232E.toInt())
        val cursor = if (System.currentTimeMillis() / 500 % 2 == 0L) "_" else ""
        if (search.isEmpty()) Render.text("Type to search...", x + 6, py + 12, GREY)
        else Render.text(search + cursor, x + 6, py + 12)
    }

    private fun drawModules(mx: Int, my: Int) {
        val x = px + SIDEBAR + 8
        val w = pw - SIDEBAR - 16
        val scale = ScaledResolution(mc).scaleFactor
        GL11.glEnable(GL11.GL_SCISSOR_TEST)
        GL11.glScissor(x * scale, mc.displayHeight - (listTop + listHeight) * scale, w * scale, listHeight * scale)

        var y = listTop - scroll
        val found = ModuleManager.search(search, category)
        for (m in found) y = drawModule(m, x, y, w) + 4
        if (found.isEmpty()) Render.text("No features here yet", x + 4, listTop + 4, GREY)
        contentHeight = y + scroll - listTop

        GL11.glDisable(GL11.GL_SCISSOR_TEST)
    }

    /** Adds a zone clipped to the visible list, so scrolled-away rows cannot be clicked. */
    private fun rowZone(x: Int, y: Int, w: Int, h: Int, click: (Int, Int, Int) -> Unit, drag: ((Int, Int) -> Unit)? = null) {
        val top = y.coerceAtLeast(listTop)
        val bottom = (y + h).coerceAtMost(listTop + listHeight)
        if (bottom > top) zones.add(Zone(x, top, w, bottom - top, click, drag))
    }

    private fun drawModule(m: Module, x: Int, start: Int, w: Int): Int {
        var y = start
        Render.rect(x, y, w, 26, 0xFF1E1E28.toInt())
        Render.text(m.name, x + 8, y + 4)
        Render.text(trim(m.description, w - 50), x + 8, y + 15, GREY)
        rowZone(x, y, w, 26, { _, _, _ -> if (!expanded.remove(m.id)) expanded.add(m.id) })
        drawSwitch(m.enabled, x + w - 30, y + 8)
        y += 26
        if (m.id !in expanded) return y

        for (s in m.settings) {
            Render.rect(x, y, w, 18, 0xFF191921.toInt())
            Render.text(s.name, x + 14, y + 5, 0xFFCCCCCC.toInt())
            val right = x + w - 8
            when (s) {
                is Toggle -> drawSwitch(s, right - 22, y + 4)
                is Slider -> {
                    val barX = right - 100
                    val fraction = ((s.value - s.min) / (s.max - s.min)).toFloat()
                    Render.bar(barX, y + 7, 100, 4, fraction, accent)
                    val label = if (s.step >= 1) s.value.toInt().toString() else String.format("%.2f", s.value)
                    Render.text(label, barX - Render.width(label) - 6, y + 5)
                    val set = { dx: Int, _: Int -> s.value = s.min + (s.max - s.min) * ((dx - barX) / 100.0).coerceIn(0.0, 1.0) }
                    rowZone(barX - 2, y, 104, 18, { a, b, _ -> set(a, b) }, set)
                }
                is Choice -> {
                    Render.text("< ${s.value} >", right - Render.width("< ${s.value} >"), y + 5, accent)
                    rowZone(x, y, w, 18, { _, _, button -> s.cycle(if (button == 1) -1 else 1) })
                }
                is Keybind -> {
                    val name = when {
                        listening == s -> "press a key..."
                        s.value == 0 -> "none"
                        else -> Keyboard.getKeyName(s.value) ?: "?"
                    }
                    Render.text("[$name]", right - Render.width("[$name]"), y + 5, accent)
                    rowZone(x, y, w, 18, { _, _, _ -> listening = s })
                }
                is ColorSetting -> {
                    Render.rect(right - 22, y + 4, 22, 10, s.value or (0xFF shl 24))
                    Render.outline(right - 22, y + 4, 22, 10, -1)
                    rowZone(x, y, w, 18, { _, _, _ -> toggleColor(s) })
                }
            }
            y += 18
            if (s is ColorSetting && openColor == s) y = drawPicker(s, x, y, w)
        }
        return y
    }

    private fun drawSwitch(t: Toggle, x: Int, y: Int) {
        Render.rect(x, y, 22, 10, if (t.value) accent else 0xFF44444F.toInt())
        Render.rect(if (t.value) x + 13 else x + 1, y + 1, 8, 8, -1)
        rowZone(x, y - 2, 22, 14, { _, _, _ -> t.value = !t.value })
    }

    private fun toggleColor(s: ColorSetting) {
        openColor = if (openColor == s) null else s
        val c = Color(s.value, true)
        hsb = Color.RGBtoHSB(c.red, c.green, c.blue, null)
    }

    /** Saturation/brightness square, hue strip and opacity strip. */
    private fun drawPicker(s: ColorSetting, x: Int, y: Int, w: Int): Int {
        val height = 68
        Render.rect(x, y, w, height, 0xFF191921.toInt())
        val sx = x + 14
        val sy = y + 2
        val cell = 4
        val cells = 16
        for (i in 0 until cells) for (j in 0 until cells) {
            val rgb = Color.HSBtoRGB(hsb[0], i / (cells - 1f), 1f - j / (cells - 1f))
            Render.rect(sx + i * cell, sy + j * cell, cell, cell, rgb)
        }
        val size = cells * cell
        val hueX = sx + size + 8
        for (j in 0 until size) Render.rect(hueX, sy + j, 10, 1, Color.HSBtoRGB(j / (size - 1f), 1f, 1f))
        val alphaX = hueX + 18
        for (j in 0 until size) {
            val a = (255 * (1f - j / (size - 1f))).toInt()
            Render.rect(alphaX, sy + j, 10, 1, (a shl 24) or (s.value and 0xFFFFFF))
        }

        fun apply(alpha: Int = s.value ushr 24) {
            s.value = (alpha shl 24) or (Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) and 0xFFFFFF)
        }

        fun unit(v: Int) = (v / (size - 1f)).coerceIn(0f, 1f)
        val square = { mx: Int, my: Int -> hsb[1] = unit(mx - sx); hsb[2] = 1f - unit(my - sy); apply() }
        val hue = { _: Int, my: Int -> hsb[0] = unit(my - sy); apply() }
        val alpha = { _: Int, my: Int -> apply((255 * (1f - unit(my - sy))).toInt()) }
        rowZone(sx, sy, size, size, { a, b, _ -> square(a, b) }, square)
        rowZone(hueX, sy, 10, size, { a, b, _ -> hue(a, b) }, hue)
        rowZone(alphaX, sy, 10, size, { a, b, _ -> alpha(a, b) }, alpha)

        val hex = String.format("#%08X", s.value)
        Render.text(hex, alphaX + 18, sy + 4)
        Render.text("Reset", alphaX + 18, sy + 20, accent)
        rowZone(alphaX + 18, sy + 18, 30, 12, { _, _, _ -> s.reset(); openColor = null })
        return y + height
    }

    private fun trim(s: String, max: Int): String =
        if (Render.width(s) <= max) s else mc.fontRendererObj.trimStringToWidth(s, max - 8) + "..."

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        listening = null
        // Last drawn is on top, so switches win over the row behind them.
        val zone = zones.lastOrNull { it.contains(mouseX, mouseY) } ?: return
        zone.click(mouseX, mouseY, mouseButton)
        if (mouseButton == 0) activeDrag = zone.drag
    }

    override fun mouseClickMove(mouseX: Int, mouseY: Int, clickedMouseButton: Int, timeSinceLastClick: Long) {
        activeDrag?.invoke(mouseX, mouseY)
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        activeDrag = null
    }

    override fun handleMouseInput() {
        super.handleMouseInput()
        val wheel = Mouse.getEventDWheel()
        if (wheel != 0) scroll = (scroll - Integer.signum(wheel) * 20).coerceIn(0, (contentHeight - listHeight).coerceAtLeast(0))
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        val bind = listening
        if (bind != null) {
            bind.value = if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_DELETE) 0 else keyCode
            listening = null
            return
        }
        when {
            keyCode == Keyboard.KEY_ESCAPE -> mc.displayGuiScreen(null)
            keyCode == Keyboard.KEY_BACK -> search = search.dropLast(1)
            ChatAllowedCharacters.isAllowedCharacter(typedChar) && search.length < 40 -> search += typedChar
            else -> return
        }
        scroll = 0
    }

    override fun onGuiClosed() {
        Keyboard.enableRepeatEvents(false)
        ConfigManager.save()
    }

    override fun doesGuiPauseGame() = false

    private companion object {
        const val SIDEBAR = 96
        val GREY = 0xFF8A8A99.toInt()
    }
}
