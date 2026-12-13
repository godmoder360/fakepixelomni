package com.godmoder360.fpomni.dungeons

import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.data.SlotItem
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.config.ConfigManager
import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Patterns
import com.godmoder360.fpomni.core.Scheduler
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.gui.Panel
import com.godmoder360.fpomni.hud.SlotHighlights
import com.godmoder360.fpomni.inventory.ContainerEvent
import com.godmoder360.fpomni.inventory.ContainerWatcher
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraft.client.Minecraft
import net.minecraftforge.client.event.GuiScreenEvent
import java.io.File

object PartyFinderModule : Module("partyfinder", "Party Finder Rules", Category.DUNGEONS, "Colours listings by your rules and announces joiners") {
    private val duplicatesRed = setting(Toggle("duplicatesRed", "Duplicates are red", "Otherwise duplicate classes are yellow", false))
    private val needTank = setting(Toggle("needTank", "Want a Tank", "Yellow when nobody is Tank", true))
    private val needHealer = setting(Toggle("needHealer", "Want a Healer", "Yellow when nobody is Healer", false))
    private val minClass = setting(Slider("minClass", "Min class level", "Red when a member is below this", 0.0, 0.0, 50.0))
    private val minCata = setting(Slider("minCata", "Min Cata requirement", "Yellow when the listing asks for less", 0.0, 0.0, 50.0))
    private val announce = setting(Toggle("announce", "Announce joiners", "Post class info in party chat while you lead", true))

    private val TITLE get() = Patterns["title.partyfinder"]
    private val recent = ArrayList<String>()
    private val verdicts = HashMap<Int, PartyRules.Verdict>()
    private val leader = LeaderTracker()
    private var keyItems = listOf("Hyperion", "Spirit Leap", "Bonzo's Staff")

    private fun rules() = PartyRules(duplicatesRed.value, needTank.value, needHealer.value, minClass.value.toInt(), minCata.value.toInt())

    override fun register() {
        loadKeyItems()
        SlotHighlights.add { slot ->
            if (!enabled.value || ContainerWatcher.current?.title?.let { TITLE.matches(it) } != true) null else verdicts[slot]?.grade?.argb
        }
        on<SecondEvent> {
            watchGear()
            saveMemory()
        }
        on<ContainerEvent> { e ->
            readProfile(e.container.title, e.container.items)
            verdicts.clear()
            if (!TITLE.matches(e.container.title)) return@on
            val rules = rules()
            for (item in e.container.items) {
                val listing = DungeonParse.listing(item.lore) ?: continue
                verdicts[item.slot] = rules.grade(listing)
            }
        }
        on<GuiScreenEvent.DrawScreenEvent.Post> {
            if (verdicts.isEmpty() || ContainerWatcher.current?.title?.let { TITLE.matches(it) } != true) return@on
            val counts = verdicts.values.groupingBy { it.grade }.eachCount()
            Panel.beside(
                listOf(
                    "§aGood: ${counts[PartyRules.Grade.GREEN] ?: 0}",
                    "§eCheck: ${counts[PartyRules.Grade.YELLOW] ?: 0}",
                    "§cAvoid: ${counts[PartyRules.Grade.RED] ?: 0}"
                )
            )
        }
        on<ChatLineEvent> { e ->
            if (e.actionBar) return@on
            val line = e.plain.trim()
            leader.read(line, Minecraft.getMinecraft().session.username)
            val joined = DungeonParse.joined(line) ?: return@on
            recent.add(joined.first)
            if (recent.size > 10) recent.removeAt(0)
            if (announce.value && leader.leading) announceJoin(joined.first, joined.second, joined.third)
        }
        Commands.register("party", "/fpomni party leader|cata|key - announcer settings") { args, reply ->
            when (args.firstOrNull()) {
                "leader" -> {
                    leader.leading = !leader.leading
                    reply("Treating you as party leader: ${leader.leading}")
                }
                "cata" -> {
                    val level = args.getOrNull(2)?.toIntOrNull()
                    if (args.size < 3 || level == null) reply("Usage: /fpomni party cata <name> <level>") else {
                        memory.setCata(args[1], level)
                        saveMemory()
                        reply("Noted: ${args[1]} is Cata $level")
                    }
                }
                "key" -> {
                    val item = args.drop(2).joinToString(" ")
                    if (args.getOrNull(1) == "add" && item.isNotEmpty()) keyItems = keyItems + item
                    if (args.getOrNull(1) == "remove") keyItems = keyItems.filterNot { it.equals(item, true) }
                    saveKeyItems()
                    reply("Key items: ${keyItems.joinToString()}")
                }
                else -> reply("Usage: /fpomni party leader | cata <name> <level> | key add|remove|list <item>")
            }
        }
    }

    private val memory by lazy { PlayerMemory(memoryData) }
    private val memoryData by lazy { JsonStore.read(playersFile()) }

    private fun playersFile() = File(GameData.configDir, "players.json")

    private fun saveMemory() {
        if (!memory.dirty) return
        memory.saved()
        ConfigManager.writer.write(playersFile(), memoryData)
    }

    /** Records the hand and armor of players in view who are in the party. */
    private fun watchGear() {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld ?: return
        val names = DungeonState.party.map { it.name } + recent
        for (other in world.playerEntities) {
            if (other === mc.thePlayer || other.name !in names) continue
            memory.saw(other.name, (0..4).mapNotNull { other.getEquipmentInSlot(it) }.map { Text.strip(it.displayName) })
        }
    }

    private fun announceJoin(name: String, cls: String?, level: Int) {
        // Waits for the player to load, so what they are wearing is known.
        Scheduler.later(30) {
            watchGear()
            val message = announcement(name, cls, level, memory.cata(name), memory.items(name), keyItems) ?: return@later
            Minecraft.getMinecraft().thePlayer?.sendChatMessage("/pc $message")
        }
    }

    /** The party chat line, or null when nothing is known about the player. */
    fun announcement(name: String, cls: String?, level: Int, cata: Int?, items: List<String>, keys: List<String>): String? {
        if (cls == null && cata == null && items.isEmpty()) return null
        val text = StringBuilder(name)
        if (cls != null) text.append(": $cls $level")
        if (cata != null) text.append(" | Cata $cata")
        if (items.isNotEmpty()) {
            // Only what has been visible on them, so an unseen item may still be in their inventory.
            val seen = keys.filter { key -> items.any { it.contains(key, true) } }
            if (seen.isNotEmpty()) text.append(" | has ${seen.joinToString()}")
            val missing = keys - seen.toSet()
            if (missing.isNotEmpty()) text.append(" | not seen: ${missing.joinToString()}")
        }
        return text.toString().take(200)
    }

    private fun readProfile(title: String, items: List<SlotItem>) {
        val name = Patterns["title.profile"].find(title)?.groupValues?.get(1) ?: return
        items.firstNotNullOfOrNull { PlayerMemory.cataIn(it.name, it.lore) }?.let { memory.setCata(name, it) }
    }

    private fun file() = File(GameData.configDir, "partyfinder.json")

    private fun loadKeyItems() {
        val saved = JsonStore.read(file()).get("keyItems")
        if (saved != null && saved.isJsonArray) keyItems = saved.asJsonArray.map { it.asString }
    }

    private fun saveKeyItems() {
        val o = JsonObject()
        val a = JsonArray()
        keyItems.forEach { a.add(JsonPrimitive(it)) }
        o.add("keyItems", a)
        JsonStore.write(file(), o.toString())
    }
}

/** Follows party chat messages to know whether you lead the party. */
class LeaderTracker {
    var leading = false

    fun read(line: String, self: String) {
        val me = Regex.escape(self)
        when {
            line.startsWith("Party Finder > Your party has been queued") ||
                line.startsWith("Party Finder > Your dungeon group has been queued") -> leading = true
            Regex("transferred to (?:\\[[^\\]]+] )?$me\\b|promoted (?:\\[[^\\]]+] )?$me to Party Leader").containsMatchIn(line) -> leading = true
            Regex("^(?:\\[[^\\]]+] )?$me invited .+ to the party").containsMatchIn(line) -> leading = true
            Regex("^You have joined .+ party!|^You left the party|disbanded|^You have been kicked from the party").containsMatchIn(line) -> leading = false
            Regex("transferred to |promoted .+ to Party Leader").containsMatchIn(line) -> leading = false
        }
    }
}
