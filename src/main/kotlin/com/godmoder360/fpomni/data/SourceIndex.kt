package com.godmoder360.fpomni.data

import com.google.gson.JsonElement
import com.google.gson.JsonObject

/** Where each item comes from, apart from crafting: shops, trades, mob drops, Kat and the forge. */
class SourceIndex {
    enum class Kind { SHOP, TRADE, DROP, KAT, FORGE }

    class Source(
        val kind: Kind,
        val who: String = "",
        val island: String = "",
        val x: Int? = null,
        val y: Int? = null,
        val z: Int? = null,
        /** Item id to amount; SKYBLOCK_COIN is coins. */
        val cost: List<Pair<String, Double>> = emptyList(),
        val chance: String = "",
        val level: Int = 0,
        val seconds: Long = 0
    )

    private val sources = HashMap<String, MutableList<Source>>()
    private val hints = HashMap<String, String>()
    private val wiki = HashMap<String, String>()
    private val places = HashMap<String, Triple<String, String, Triple<Int, Int, Int>?>>()

    /** Variants such as pet tiers ("X;4") share one entry under "X". */
    private fun key(id: String) = id.substringBefore(';')

    /** Upgrades are per rarity, so they are kept under the exact id ("X;4"), not the shared one. */
    private val upgrades = HashMap<String, MutableList<Source>>()

    fun of(id: String): List<Source> = sources[key(id)] ?: emptyList()
    fun upgrade(id: String): List<Source> = upgrades[id] ?: emptyList()
    fun hasUpgrade(id: String): Boolean = upgrades.keys.any { key(it) == key(id) }
    fun hint(id: String): String? = hints[key(id)]
    fun wiki(id: String): String? = wiki[key(id)]

    /** Name, island and coordinates of an NPC or world item, if it has them. */
    fun place(id: String): Triple<String, String, Triple<Int, Int, Int>?>? = places[id]

    private fun add(id: String, s: Source) {
        val list = sources.getOrPut(key(id)) { ArrayList() }
        if (list.size < MAX_PER_ITEM) list.add(s)
    }

    private fun strip(s: String) = FORMAT.replace(s, "").trim()

    private fun pair(text: String): Pair<String, Double> {
        val colon = text.lastIndexOf(':')
        if (colon <= 0) return text to 1.0
        return text.substring(0, colon) to (text.substring(colon + 1).toDoubleOrNull() ?: 1.0)
    }

    private fun strings(e: JsonElement?): List<String> =
        if (e != null && e.isJsonArray) e.asJsonArray.mapNotNull { if (it.isJsonPrimitive) it.asString else null } else emptyList()

    fun feed(id: String, json: JsonObject) {
        val name = strip(json.get("displayname")?.asString ?: id).removeSuffix("(NPC)").trim()
        val island = json.get("island")?.asString ?: ""
        val x = json.get("x")?.asDouble?.toInt()
        val y = json.get("y")?.asDouble?.toInt()
        val z = json.get("z")?.asDouble?.toInt()
        if (island.isNotEmpty() || x != null) places[id] = Triple(name, island, if (x != null && y != null && z != null) Triple(x, y, z) else null)

        json.get("info")?.takeIf { it.isJsonArray }?.asJsonArray?.firstOrNull { it.isJsonPrimitive && it.asString.startsWith("http") }
            ?.let { wiki[key(id)] = it.asString }

        val lore = strings(json.get("lore")).map { strip(it) }
        for ((i, line) in lore.withIndex()) {
            if (!HINT.containsMatchIn(line)) continue
            val text = (line + " " + lore.getOrElse(i + 1) { "" }).trim()
            if (!text.contains('{') && text.length in 12..140) {
                hints.putIfAbsent(key(id), text)
                break
            }
        }

        val recipes = ArrayList<JsonObject>()
        json.get("recipes")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { if (it.isJsonObject) recipes.add(it.asJsonObject) }
        for (r in recipes) when (r.get("type")?.asString) {
            "npc_shop" -> {
                val result = r.get("result")?.asString ?: continue
                add(pair(result).first, Source(Kind.SHOP, name, island, x, y, z, strings(r.get("cost")).map(::pair)))
            }
            "trade" -> {
                val result = r.get("result")?.asString ?: continue
                val cost = r.get("cost")?.takeIf { it.isJsonPrimitive }?.asString?.let { listOf(pair(it)) } ?: strings(r.get("cost")).map(::pair)
                add(pair(result).first, Source(Kind.TRADE, name, island, x, y, z, cost))
            }
            "drops" -> {
                val mob = strip(r.get("name")?.asString ?: name)
                val level = r.get("level")?.asInt ?: 0
                r.get("drops")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { d ->
                    if (!d.isJsonObject) return@forEach
                    val item = d.asJsonObject.get("id")?.asString ?: return@forEach
                    add(pair(item).first, Source(Kind.DROP, mob, level = level, chance = d.asJsonObject.get("chance")?.asString ?: ""))
                }
            }
            "katgrade" -> {
                val out = r.get("output")?.asString ?: continue
                val input = r.get("input")?.asString
                val cost = ArrayList<Pair<String, Double>>()
                if (input != null) cost.add(input to 1.0)
                r.get("coins")?.asDouble?.let { cost.add("SKYBLOCK_COIN" to it) }
                strings(r.get("items")).forEach { cost.add(pair(it)) }
                upgrades.getOrPut(out) { ArrayList() }.add(Source(Kind.KAT, "Kat", cost = cost, seconds = r.get("time")?.asLong ?: 0L))
            }
            "forge" -> {
                val out = r.get("overrideOutputId")?.asString ?: id
                add(out, Source(Kind.FORGE, cost = strings(r.get("inputs")).map(::pair), seconds = (r.get("duration")?.asLong ?: 0L) / 1000))
            }
        }
    }

    private companion object {
        const val MAX_PER_ITEM = 12
        val FORMAT = Regex("§.")
        val HINT = Regex("(?i)(bring it to|obtained|dropped by|sold by|purchased? from|found (in|by)|talk to|rare drop|unlock(ed)? by|reward)")
    }
}
