package com.godmoder360.fpomni.dungeons

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive

/**
 * Marked blocks and two-point paths per room, in room coordinates.
 * Layout: {"Room": ["x,y,z,name"], "_paths": {"Room": ["x,y,z|x,y,z|name"]}}
 */
class BreakerRoutes(val data: JsonObject) {
    /** The name is not part of equality: a block is identified by its position. */
    data class Block(val x: Int, val y: Int, val z: Int) {
        var name = ""
        val key get() = "$x,$y,$z"
    }

    data class Path(val from: Block, val to: Block, val name: String = "")

    private fun strings(o: JsonObject?, room: String): List<String> =
        o?.get(room)?.takeIf { it.isJsonArray }?.asJsonArray?.map { it.asString } ?: emptyList()

    private fun store(o: JsonObject, room: String, lines: List<String>) {
        if (lines.isEmpty()) {
            o.remove(room)
            return
        }
        val array = JsonArray()
        lines.forEach { array.add(JsonPrimitive(it)) }
        o.add(room, array)
    }

    private fun parse(text: String): Block? {
        val parts = text.split(",", limit = 4)
        if (parts.size < 3) return null
        val x = parts[0].trim().toIntOrNull() ?: return null
        val y = parts[1].trim().toIntOrNull() ?: return null
        val z = parts[2].trim().toIntOrNull() ?: return null
        return Block(x, y, z).also { it.name = parts.getOrElse(3) { "" } }
    }

    fun blocks(room: String): List<Block> = strings(data, room).mapNotNull { parse(it) }

    private fun put(room: String, blocks: List<Block>) =
        store(data, room, blocks.map { if (it.name.isEmpty()) it.key else "${it.key},${it.name}" })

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

    /** Names [block], or the newest mark when [block] is null or unmarked. */
    fun name(room: String, block: Block?, name: String): Boolean {
        val list = blocks(room)
        if (list.isEmpty()) return false
        val target = list.firstOrNull { it == block } ?: list.last()
        target.name = clean(name)
        put(room, list)
        return true
    }

    fun undo(room: String): Boolean {
        val list = blocks(room)
        if (list.isEmpty()) return false
        put(room, list.dropLast(1))
        return true
    }

    private fun pathData(create: Boolean): JsonObject? {
        data.get(PATHS)?.takeIf { it.isJsonObject }?.let { return it.asJsonObject }
        return if (create) JsonObject().also { data.add(PATHS, it) } else null
    }

    fun paths(room: String): List<Path> = strings(pathData(false), room).mapNotNull {
        val parts = it.split("|", limit = 3)
        val a = parts.getOrNull(0)?.let(::parse)
        val b = parts.getOrNull(1)?.let(::parse)
        if (a == null || b == null) null else Path(a, b, parts.getOrElse(2) { "" })
    }

    private fun putPaths(room: String, paths: List<Path>) =
        store(pathData(true)!!, room, paths.map { "${it.from.key}|${it.to.key}|${it.name}" })

    fun addPath(room: String, from: Block, to: Block): Boolean {
        val list = paths(room)
        if (from == to || list.size >= MAX) return false
        putPaths(room, list + Path(from, to))
        return true
    }

    fun namePath(room: String, name: String): Boolean {
        val list = paths(room)
        if (list.isEmpty()) return false
        putPaths(room, list.dropLast(1) + list.last().copy(name = clean(name)))
        return true
    }

    fun undoPath(room: String): Boolean {
        val list = paths(room)
        if (list.isEmpty()) return false
        putPaths(room, list.dropLast(1))
        return true
    }

    fun clear(room: String) {
        put(room, emptyList())
        if (pathData(false) != null) putPaths(room, emptyList())
    }

    private fun rooms(): Set<String> =
        data.entrySet().map { it.key }.filter { !it.startsWith("_") }.toSet() +
            (pathData(false)?.entrySet()?.map { it.key } ?: emptyList())

    /** Room, marked blocks, paths. */
    fun summary(): List<Triple<String, Int, Int>> =
        rooms().sorted().map { Triple(it, blocks(it).size, paths(it).size) }

    /**
     * Copies rooms shipped with the mod. Each room is offered once, so clearing it stays cleared,
     * and a room you already marked yourself is never touched.
     */
    fun seed(bundled: JsonObject): Boolean {
        val shipped = BreakerRoutes(bundled)
        val done = strings(data, SEEDED).toMutableList()
        val mine = rooms()
        var changed = false
        for ((room, _, _) in shipped.summary()) {
            if (room in done) continue
            done.add(room)
            changed = true
            if (room in mine) continue
            put(room, shipped.blocks(room))
            shipped.paths(room).takeIf { it.isNotEmpty() }?.let { putPaths(room, it) }
        }
        if (changed) store(data, SEEDED, done)
        return changed
    }

    private fun clean(name: String) = name.replace("|", "/").replace("§", "").trim().take(40)

    companion object {
        const val MAX = 200
        private const val PATHS = "_paths"
        private const val SEEDED = "_seeded"
    }
}
