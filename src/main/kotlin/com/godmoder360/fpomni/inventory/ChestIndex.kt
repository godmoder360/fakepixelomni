package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.data.SlotItem
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive

data class BlockXYZ(val x: Int, val y: Int, val z: Int) {
    val key get() = "$x,$y,$z"
}

/** One remembered item: name plus the lore text used for searching. */
data class StoredItem(val name: String, val text: String, val count: Int)

/** A remembered chest. [other] is the second half of a double chest. */
data class ChestRecord(val pos: BlockXYZ, val other: BlockXYZ?, val items: List<StoredItem>) {
    /** How many items match: name or any lore line contains the query, like Aetheria's search. */
    fun matches(query: String): Int {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return 0
        return items.filter { it.name.lowercase().contains(q) || it.text.contains(q) }.sumOf { it.count }
    }
}

/** The chest records of one island, stored as JSON keyed by position. */
object ChestIndex {
    /** Both halves of a double chest share the record of the lower position. */
    fun canonical(a: BlockXYZ, b: BlockXYZ?): Pair<BlockXYZ, BlockXYZ?> {
        if (b == null) return a to null
        val aFirst = compareValuesBy(a, b, { it.x }, { it.y }, { it.z }) <= 0
        return if (aFirst) a to b else b to a
    }

    fun record(pos: BlockXYZ, other: BlockXYZ?, items: List<SlotItem>): ChestRecord {
        val (first, second) = canonical(pos, other)
        return ChestRecord(first, second, items.map { StoredItem(it.name, it.lore.joinToString("\n").lowercase(), it.count) })
    }

    /** Saves a record, dropping any older one that shares a block. Returns false if nothing changed. */
    fun put(data: JsonObject, chest: ChestRecord): Boolean {
        val json = toJson(chest)
        if (data.get(chest.pos.key) == json) return false
        remove(data, chest.pos)
        chest.other?.let { remove(data, it) }
        data.add(chest.pos.key, json)
        return true
    }

    fun remove(data: JsonObject, pos: BlockXYZ): Boolean {
        val stale = all(data).filter { it.pos == pos || it.other == pos }
        stale.forEach { data.remove(it.pos.key) }
        return stale.isNotEmpty()
    }

    fun all(data: JsonObject): List<ChestRecord> = data.entrySet().mapNotNull { (key, value) ->
        try {
            val o = value.asJsonObject
            val pos = parse(key) ?: return@mapNotNull null
            val other = o.get("other")?.asString?.let { parse(it) }
            val items = o.getAsJsonArray("items").map {
                val i = it.asJsonObject
                StoredItem(i.get("n").asString, i.get("t").asString, i.get("c").asInt)
            }
            ChestRecord(pos, other, items)
        } catch (e: RuntimeException) {
            null
        }
    }

    private fun toJson(chest: ChestRecord): JsonObject {
        val o = JsonObject()
        chest.other?.let { o.add("other", JsonPrimitive(it.key)) }
        val array = JsonArray()
        for (item in chest.items) {
            val i = JsonObject()
            i.add("n", JsonPrimitive(item.name))
            i.add("t", JsonPrimitive(item.text))
            i.add("c", JsonPrimitive(item.count))
            array.add(i)
        }
        o.add("items", array)
        return o
    }

    private fun parse(s: String): BlockXYZ? {
        val p = s.split(",").mapNotNull { it.toIntOrNull() }
        return if (p.size == 3) BlockXYZ(p[0], p[1], p[2]) else null
    }
}
