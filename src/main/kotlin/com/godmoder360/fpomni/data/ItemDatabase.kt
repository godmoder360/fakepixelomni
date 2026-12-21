package com.godmoder360.fpomni.data

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.InputStream

/**
 * The bundled NotEnoughUpdates item data. [open] maps a path under assets/fpomni/ to a
 * stream. [load] is slow (thousands of small files), so call it off the client thread.
 */
class ItemDatabase(private val open: (String) -> InputStream?) {
    @Volatile
    var ready = false
        private set

    private var items: Map<String, ItemDef> = emptyMap()
    private var names: Map<String, String> = emptyMap()

    /** Accessory upgrade chains and ids the game does not count, from constants/misc.json. */
    var upgrades: Map<String, List<String>> = emptyMap()
        private set
    var ignoredAccessories: Set<String> = emptySet()
        private set

    /** Where items come from besides crafting. */
    val sources = SourceIndex()

    operator fun get(id: String): ItemDef? = items[id]
    fun all(): Collection<ItemDef> = items.values
    fun idByName(name: String): String? = names[name.lowercase()]
    fun name(id: String): String = items[id]?.name ?: id

    fun load() {
        val index = open("neu/index.txt")?.bufferedReader(Charsets.UTF_8)?.use { it.readLines() } ?: emptyList()
        val loaded = HashMap<String, ItemDef>(index.size * 2)
        for (id in index) {
            val json = json("neu/items/$id.json") ?: continue
            loaded[id] = read(id, json)
            sources.feed(id, json)
        }
        val byName = HashMap<String, String>()
        // Plain ids first, so pet and book variants ("X;4") never shadow a real item.
        for (def in loaded.values.sortedWith(compareBy<ItemDef>({ ';' in it.id }, { it.id.length }, { it.id }))) {
            byName.putIfAbsent(def.name.lowercase(), def.id)
            // Pets are named "[Lvl {LVL}] Grandma Wolf"; searching just "Grandma Wolf" should find them.
            if (def.name.startsWith(PET_PREFIX)) byName.putIfAbsent(def.name.removePrefix(PET_PREFIX).lowercase(), def.id)
        }
        json("neu/constants/misc.json")?.let { misc ->
            misc.get("talisman_upgrades")?.takeIf { it.isJsonObject }?.let { o ->
                upgrades = o.asJsonObject.entrySet().associate { e -> e.key to strings(e.value) }
            }
            ignoredAccessories = strings(misc.get("ignored_talisman")).toSet()
        }
        items = loaded
        names = byName
        ready = true
    }

    fun json(path: String): JsonObject? = try {
        open(path)?.reader(Charsets.UTF_8)?.use { JsonParser().parse(it) }?.takeIf { it.isJsonObject }?.asJsonObject
    } catch (e: Exception) {
        null
    }

    private fun strings(e: JsonElement?): List<String> =
        if (e != null && e.isJsonArray) e.asJsonArray.map { it.asString } else emptyList()

    private fun read(id: String, json: JsonObject): ItemDef {
        val name = strip(json.get("displayname")?.asString ?: id)
        val lore = strings(json.get("lore")).map { strip(it) }
        val recipes = ArrayList<Recipe>()
        json.get("recipe")?.takeIf { it.isJsonObject }?.let { recipe(id, it.asJsonObject)?.let { r -> recipes.add(r) } }
        json.get("recipes")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach {
            if (it.isJsonObject) recipe(id, it.asJsonObject)?.let { r -> recipes.add(r) }
        }
        return ItemDef(id, name, lore, recipes)
    }

    /** Crafting grid and forge recipes; shop trades and mob drops are not crafts. */
    private fun recipe(id: String, o: JsonObject): Recipe? {
        val type = o.get("type")?.asString ?: "crafting"
        val parts = when (type) {
            "crafting" -> GRID.mapNotNull { o.get(it)?.asString }
            "forge" -> strings(o.get("inputs"))
            else -> return null
        }
        val inputs = LinkedHashMap<String, Int>()
        for (part in parts) {
            if (part.isBlank()) continue
            val colon = part.lastIndexOf(':')
            val input = if (colon > 0) part.substring(0, colon) else part
            val amount = if (colon > 0) part.substring(colon + 1).toDoubleOrNull()?.toInt() ?: 1 else 1
            inputs[input] = (inputs[input] ?: 0) + amount
        }
        if (inputs.isEmpty() || id in inputs) return null
        val count = o.get("count")?.asDouble?.toInt() ?: 1
        return Recipe(count.coerceAtLeast(1), inputs)
    }

    private fun strip(s: String) = FORMAT.replace(s, "")

    private companion object {
        const val PET_PREFIX = "[Lvl {LVL}] "
        val FORMAT = Regex("§.")
        val GRID = listOf("A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3")
    }
}
