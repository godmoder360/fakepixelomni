package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.gui.Panel
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.inventory.GuiContainer
import net.minecraft.event.ClickEvent
import net.minecraft.util.ChatComponentText
import net.minecraft.util.ChatStyle
import net.minecraftforge.client.event.GuiScreenEvent
import java.io.File

/**
 * Search for an item in Aetheria's search bar and a box shows how to get it, including items you
 * cannot craft. Also `/fpomni howto <item>`, and your own notes in config/fpomni/howto.json.
 */
object HowtoModule : Module("howto", "How to Get", Category.INVENTORY, "Where to get an item you search for, when it cannot be crafted") {
    private val panel = setting(Toggle("panel", "Box beside search", "Show the box while the search bar has text", true))

    private var notes = JsonObject()
    private var lastText = ""
    private var shown: List<String> = emptyList()

    private fun file() = File(GameData.configDir, "howto.json")

    private fun load() {
        notes = JsonObject()
        // Shipped entries first, then yours, which win.
        listOf(GameData.items.json("data/howto.json"), JsonStore.read(file())).forEach { source ->
            source?.entrySet()?.filter { !it.key.startsWith("_") }?.forEach { notes.add(it.key.lowercase(), it.value) }
        }
    }

    private fun keyFor(text: String): String? {
        val id = Howto.match(GameData.items, text) ?: return null
        return id
    }

    private fun linesFor(text: String): List<String> {
        val id = keyFor(text) ?: return emptyList()
        val item = Howto.def(GameData.items, id) ?: return emptyList()
        return listOf("§b${item.name.removePrefix("[Lvl {LVL}] ")}") + Howto.lines(GameData.items, notes, id).ifEmpty { listOf("§7No source known") }
    }

    override fun register() {
        load()
        on<GuiScreenEvent.DrawScreenEvent.Post> { e ->
            if (!panel.value || e.gui !is GuiContainer || !GameData.items.ready) return@on
            val text = AetheriaSearch.text()?.trim() ?: return@on
            if (text.length < 3) return@on
            // Matching scans every item, so only redo it when the text changes.
            if (text != lastText) {
                lastText = text
                shown = linesFor(text)
            }
            Panel.beside(shown.take(8), true)
        }
        Commands.register("howto", "/fpomni howto <item> | add <item> = <text> | remove <item> - where to get an item") { args, reply ->
            if (!GameData.items.ready) return@register reply("Item data is still loading")
            when (args.firstOrNull()?.lowercase()) {
                "add" -> {
                    val parts = args.drop(1).joinToString(" ").split("=", limit = 2)
                    val id = parts.getOrNull(0)?.trim()?.let { Howto.match(GameData.items, it) }
                    val text = parts.getOrNull(1)?.trim()
                    if (id == null || text.isNullOrEmpty()) return@register reply("Usage: /fpomni howto add grandma wolf = Talk to Shaggy in Spider's Den")
                    val mine = JsonStore.read(file())
                    mine.add(id.lowercase(), JsonPrimitive(text))
                    JsonStore.write(file(), JsonStore.render(mine))
                    load()
                    lastText = ""
                    reply("Saved for ${GameData.items.name(id)}")
                }
                "remove" -> {
                    val id = Howto.match(GameData.items, args.drop(1).joinToString(" "))
                    val mine = JsonStore.read(file())
                    if (id != null && mine.has(id.lowercase())) {
                        mine.remove(id.lowercase())
                        JsonStore.write(file(), JsonStore.render(mine))
                        load()
                        lastText = ""
                        reply("Removed your note")
                    } else reply("No note of yours for that item")
                }
                null -> reply("Usage: /fpomni howto <item>")
                else -> {
                    val text = args.joinToString(" ")
                    val lines = linesFor(text)
                    if (lines.isEmpty()) return@register reply("Unknown item '$text'")
                    lines.forEach { reply(it) }
                    val id = keyFor(text) ?: return@register
                    GameData.items.sources.wiki(id)?.let { url ->
                        val link = ChatComponentText("§b[Omni] §nWiki page")
                        link.setChatStyle(ChatStyle().setChatClickEvent(ClickEvent(ClickEvent.Action.OPEN_URL, url)))
                        Minecraft.getMinecraft().thePlayer?.addChatMessage(link)
                    }
                }
            }
        }
    }
}
