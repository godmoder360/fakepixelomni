package com.godmoder360.fpomni.dungeons

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive

/**
 * What has been seen of other players. The server never sends another player's Catacombs level
 * or inventory on request, so this keeps every sighting for later.
 */
class PlayerMemory(private val data: JsonObject) {
    var dirty = false
        private set

    fun saved() {
        dirty = false
    }

    private fun entry(name: String): JsonObject {
        val key = name.lowercase()
        data.get(key)?.takeIf { it.isJsonObject }?.let { return it.asJsonObject }
        val o = JsonObject()
        data.add(key, o)
        return o
    }

    private fun find(name: String) = data.get(name.lowercase())?.takeIf { it.isJsonObject }?.asJsonObject

    fun cata(name: String): Int? = find(name)?.get("cata")?.asInt

    fun setCata(name: String, level: Int) {
        if (level <= 0 || cata(name) == level) return
        entry(name).add("cata", JsonPrimitive(level))
        dirty = true
    }

    fun items(name: String): List<String> =
        find(name)?.getAsJsonArray("items")?.map { it.asString } ?: emptyList()

    /** Adds items seen on a player, newest last, keeping at most [MAX_ITEMS]. */
    fun saw(name: String, items: Collection<String>) {
        val old = items(name)
        val fresh = items.filter { it.isNotBlank() && it !in old }.distinct()
        if (fresh.isEmpty()) return
        val array = JsonArray()
        (old + fresh).takeLast(MAX_ITEMS).forEach { array.add(JsonPrimitive(it)) }
        entry(name).add("items", array)
        dirty = true
    }

    companion object {
        private const val MAX_ITEMS = 30
        private val LEVEL = Regex("Catacombs(?: Level)?:? ([IVXL]+|\\d+)\\b")

        /** A Catacombs level written in a menu item's name or lore. */
        fun cataIn(name: String, lore: List<String>): Int? = (listOf(name) + lore)
            .firstNotNullOfOrNull { LEVEL.find(it) }?.let { DungeonParse.roman(it.groupValues[1]) }?.takeIf { it in 1..60 }
    }
}
