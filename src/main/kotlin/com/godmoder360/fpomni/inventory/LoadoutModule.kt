package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.data.Container
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraft.client.Minecraft

object LoadoutModule : Module("loadouts", "Loadout Reminder", Category.INVENTORY, "Warns when you arrive with the wrong pet, power or gear") {
    private val SUMMON = Regex("^You summoned your (.+?)!")
    private val AUTOPET = Regex("^Autopet equipped your \\[Lvl \\d+] (.+?)!")
    private var lastLocation = ""
    private var countdown = 0

    override fun register() {
        on<ChatLineEvent> { e ->
            if (e.actionBar) return@on
            val line = e.plain.trim()
            (SUMMON.find(line) ?: AUTOPET.find(line))?.let { remember("pet", it.groupValues[1].trim(' ', '✦')) }
            if (line.startsWith("You despawned your ")) remember("pet", "")
        }
        on<ContainerEvent> { read(it.container) }
        on<SecondEvent> {
            if (!SkyBlockState.inSkyBlock) return@on
            val here = SkyBlockState.location
            if (here != lastLocation) {
                lastLocation = here
                countdown = 3 // Let armor and autopet settle after a warp.
            } else if (countdown > 0 && --countdown == 0) check()
        }
        Commands.register("loadout", "/fpomni loadout save|island|remove|list|check <name> [area]") { args, reply -> command(args, reply) }
    }

    private fun seen() = ProfileStore.section("gear")
    private fun saved() = ProfileStore.section("loadouts")

    fun remember(key: String, value: String) {
        if (seen().get(key)?.asString == value) return
        seen().add(key, JsonPrimitive(value))
        ProfileStore.markDirty("gear")
        ProfileStore.flush()
    }

    private fun read(c: Container) {
        if (!SkyBlockState.inSkyBlock) return
        if (c.title.startsWith("Pets") || c.title.startsWith("(")) {
            c.items.firstOrNull { i -> i.lore.any { it.startsWith("Click to despawn") } }
                ?.let { remember("pet", it.name.substringAfter("] ").trim(' ', '✦')) }
        }
        if (c.title.startsWith("Accessory Bag")) {
            for (item in c.items) {
                item.lore.firstOrNull { it.startsWith("Selected Power: ") }
                    ?.let { remember("power", it.substringAfter(": ").trim()) }
                if (item.lore.any { it.trim() == "Power is selected!" }) remember("power", item.name)
            }
        }
        if (c.title.startsWith("Your Equipment")) {
            val names = c.items.filter { i -> i.id.isNotEmpty() && i.lore.lastOrNull()?.let { l -> EQUIPMENT.any { l.contains(it) } } == true }
            val array = JsonArray()
            names.forEach { array.add(JsonPrimitive(it.name)) }
            seen().add("equipment", array)
            ProfileStore.markDirty("gear")
            ProfileStore.flush()
        }
    }

    fun gear(): Gear {
        val data: JsonObject = seen()
        val armor = Minecraft.getMinecraft().thePlayer?.inventory?.armorInventory
            ?.mapNotNull { s -> s?.let { Text.strip(it.displayName) } }
        return Gear(
            data.get("pet")?.asString,
            data.get("power")?.asString,
            armor,
            data.get("equipment")?.asJsonArray?.map { it.asString }
        )
    }

    private fun loadouts() = saved().entrySet().filter { it.value.isJsonObject }
        .map { Loadout.fromJson(it.key, it.value.asJsonObject) }

    /** What is missing from the saved loadout [name]; empty if there is none. */
    fun problems(name: String): List<String> = loadouts().firstOrNull { it.name == name }?.problems(gear()) ?: emptyList()

    private fun check() {
        val matching = loadouts().filter { it.appliesTo(SkyBlockState.location) }
        if (matching.isEmpty()) return
        val now = gear()
        // Any one satisfied checklist for this island is enough.
        val results = matching.map { it to it.problems(now) }
        if (results.any { it.second.isEmpty() }) return
        val (loadout, problems) = results.minByOrNull { it.second.size } ?: return
        Notifications.show("§c${loadout.name}: check your setup", 6)
        problems.forEach { Notifications.show("§e$it", 6, null) }
    }

    private fun command(args: List<String>, reply: (String) -> Unit) {
        val action = args.getOrNull(0)?.lowercase() ?: "list"
        val name = args.getOrNull(1)?.lowercase()
        if (action == "list") {
            val all = loadouts()
            if (all.isEmpty()) return reply("None yet. Wear a setup, then /fpomni loadout save <name>")
            return all.forEach {
                reply("${it.name} [${it.islands.joinToString()}] pet=${it.pet} power=${it.power}")
            }
        }
        if (name == null) return reply("Give the loadout a name")
        val existing = loadouts().firstOrNull { it.name == name }
        when (action) {
            "save" -> {
                val now = gear()
                val new = Loadout(
                    name, existing?.islands ?: emptyList(), now.pet ?: "", now.power ?: "",
                    now.armor ?: emptyList(), now.equipment ?: emptyList()
                )
                saved().add(name, new.toJson())
                reply("Saved $name. Add areas: /fpomni loadout island $name <area>")
            }
            "island" -> {
                val area = args.drop(2).joinToString(" ")
                if (existing == null || area.isEmpty()) return reply("Usage: /fpomni loadout island <saved name> <area>")
                saved().add(name, existing.copy(islands = existing.islands + area).toJson())
                reply("$name now applies to $area")
            }
            "remove" -> {
                saved().remove(name)
                reply("Removed $name")
            }
            "check" -> {
                val l = existing ?: return reply("No loadout called $name")
                val problems = l.problems(gear())
                if (problems.isEmpty()) reply("§a$name is ready") else problems.forEach { reply("§e$it") }
                return
            }
            else -> return reply("Unknown action $action")
        }
        ProfileStore.markDirty("loadouts")
        ProfileStore.flush()
    }

    private val EQUIPMENT = listOf("NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET")
}
