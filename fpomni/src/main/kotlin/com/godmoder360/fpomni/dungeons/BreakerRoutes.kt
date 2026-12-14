package com.godmoder360.fpomni.dungeons

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive

/** Marked blocks per room, in the order they were marked, in room coordinates. */
class BreakerRoutes(val data: JsonObject) {
    data class Block(val x: Int, val y: Int, val z: Int)

    fun blocks(room: String): List<Block> {
        val array = data.get(room)?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
        return array.mapNotNull { e ->
            val n = e.asString.split(",").mapNotNull { it.trim().toIntOrNull() }
            if (n.size == 3) Block(n[0], n[1], n[2]) else null
        }
    }

    private fun put(room: String, blocks: List<Block>) {
        if (blocks.isEmpty()) {
            data.remove(room)
            return
        }
        val array = JsonArray()
        blocks.forEach { array.add(JsonPrimitive("${it.x},${it.y},${it.z}")) }
        data.add(room, array)
    }

    /** False if it was already marked or the room is full. */
    fun add(room: String, block: Block): Boolean {
        val list = blocks(room)
        if (block in list || list.size >= MAX) return false
        put(room, list + block)
        return true
    }

    fun remove(room: String, block: Block): Boolean {
        val list = blocks(room)
        if (block !in list) return false
        put(room, list - block)
        return true
    }

    fun undo(room: String): Boolean {
        val list = blocks(room)
        if (list.isEmpty()) return false
        put(room, list.dropLast(1))
        return true
    }

    fun clear(room: String) = put(room, emptyList())

    fun summary(): List<Pair<String, Int>> = data.entrySet().map { it.key to blocks(it.key).size }.sortedBy { it.first }

    companion object {
        const val MAX = 200
    }
}
