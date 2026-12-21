package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.config.obj
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.hud.Render
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.inventory.GuiInventory
import net.minecraft.command.CommandBase
import net.minecraft.command.ICommandSender
import net.minecraftforge.client.ClientCommandHandler
import net.minecraftforge.client.event.GuiScreenEvent
import net.minecraftforge.fml.common.gameevent.InputEvent
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse
import java.io.File

/**
 * Command buttons in your inventory, command aliases and keys that run commands.
 * All three come from config/fpomni/shortcuts.json, which is created with examples.
 */
object ShortcutsModule : Module("shortcuts", "Command Shortcuts", Category.GENERAL, "Inventory buttons, command aliases and command keys from shortcuts.json") {
    private val buttons = setting(Toggle("buttons", "Inventory buttons", "Show the buttons in your inventory", true))
    private val left = setting(Slider("x", "Buttons X", "Distance from the left edge", 4.0, 0.0, 400.0, 2.0))
    private val top = setting(Slider("y", "Buttons Y", "Distance from the top edge", 4.0, 0.0, 300.0, 2.0))

    private class Button(val label: String, val command: String)

    private val list = ArrayList<Button>()
    private val keys = HashMap<Int, String>()
    private fun file() = File(GameData.configDir, "shortcuts.json")

    private const val DEFAULT = """{
  "_comment": "buttons: shown in your inventory. aliases: /name runs the command. keys: key name runs the command.",
  "buttons": [
    {"label": "Pets", "command": "/pets"},
    {"label": "Wardrobe", "command": "/wardrobe"},
    {"label": "Storage", "command": "/storage"},
    {"label": "Menu", "command": "/sbmenu"}
  ],
  "aliases": {"d": "/warp dungeon"},
  "keys": {}
}"""

    private fun slash(c: String) = if (c.startsWith("/")) c else "/$c"

    private class Alias(private val name: String, private val target: String) : CommandBase() {
        override fun getCommandName() = name
        override fun getCommandUsage(sender: ICommandSender) = "/$name"
        override fun getRequiredPermissionLevel() = 0
        override fun canCommandSenderUseCommand(sender: ICommandSender) = true
        override fun processCommand(sender: ICommandSender, args: Array<String>) {
            Minecraft.getMinecraft().thePlayer?.sendChatMessage((listOf(target) + args).joinToString(" "))
        }
    }

    private fun load() {
        if (!file().exists()) JsonStore.write(file(), DEFAULT)
        val root = JsonStore.read(file())
        root.get("buttons")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { e ->
            if (!e.isJsonObject) return@forEach
            val label = e.asJsonObject.get("label")?.asString
            val command = e.asJsonObject.get("command")?.asString
            if (label != null && command != null && list.size < 12) list.add(Button(label, slash(command)))
        }
        for ((name, target) in root.obj("keys").entrySet()) {
            val code = Keyboard.getKeyIndex(name.uppercase())
            if (code != 0 && target.isJsonPrimitive) keys[code] = slash(target.asString)
        }
        for ((name, target) in root.obj("aliases").entrySet()) {
            // Never shadow our own command.
            if (name.lowercase() != "fpomni" && target.isJsonPrimitive) {
                ClientCommandHandler.instance.registerCommand(Alias(name.removePrefix("/"), slash(target.asString)))
            }
        }
    }

    private fun mouse(gui: net.minecraft.client.gui.GuiScreen): Pair<Int, Int> {
        val mc = Minecraft.getMinecraft()
        return Mouse.getEventX() * gui.width / mc.displayWidth to gui.height - Mouse.getEventY() * gui.height / mc.displayHeight - 1
    }

    private fun slot(i: Int) = Triple(left.value.toInt(), top.value.toInt() + i * 14, 60)

    override fun register() {
        load()
        on<GuiScreenEvent.DrawScreenEvent.Post> { e ->
            if (e.gui !is GuiInventory || !buttons.value) return@on
            list.forEachIndexed { i, b ->
                val (x, y, w) = slot(i)
                Render.rect(x, y, w, 12, 0xC0202028.toInt())
                Render.outline(x, y, w, 12, 0xFF55FFFF.toInt())
                Render.text(b.label, x + (w - Render.width(b.label)) / 2, y + 2)
            }
        }
        on<GuiScreenEvent.MouseInputEvent.Pre> { e ->
            if (e.gui !is GuiInventory || !buttons.value || !Mouse.getEventButtonState() || Mouse.getEventButton() != 0) return@on
            val (mx, my) = mouse(e.gui)
            list.forEachIndexed { i, b ->
                val (x, y, w) = slot(i)
                if (mx >= x && mx < x + w && my >= y && my < y + 12) {
                    e.isCanceled = true
                    Minecraft.getMinecraft().displayGuiScreen(null)
                    Minecraft.getMinecraft().thePlayer?.sendChatMessage(b.command)
                    return@on
                }
            }
        }
        on<InputEvent.KeyInputEvent> {
            if (Minecraft.getMinecraft().currentScreen != null || !Keyboard.getEventKeyState()) return@on
            keys[Keyboard.getEventKey()]?.let { Minecraft.getMinecraft().thePlayer?.sendChatMessage(it) }
        }
    }
}
