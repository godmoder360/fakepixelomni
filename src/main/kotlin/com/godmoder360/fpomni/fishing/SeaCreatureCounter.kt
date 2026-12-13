package com.godmoder360.fpomni.fishing

/** Remembers when each nearby sea creature was first seen. */
class SeaCreatureCounter(names: Collection<String>) {
    private val patterns = names.sortedByDescending { it.length }
        .map { it to Regex("(?<![A-Za-z])${Regex.escape(it)}(?![A-Za-z])") }

    data class Seen(val name: String, val since: Long)

    private val seen = LinkedHashMap<Int, Seen>()
    private var full = false
    private val mine = HashSet<Int>()

    private class Catch(val name: String, val time: Long, val x: Double, val z: Double)

    private val catches = ArrayList<Catch>()

    val mineCount get() = mine.size

    /** A catch message: the creature appears where the bobber was. */
    fun caught(name: String, now: Long, x: Double, z: Double) {
        catches.add(Catch(name, now, x, z))
        if (catches.size > 4) catches.removeAt(0)
    }

    /** Offers a tag's position to recent catches; one catch claims one creature. */
    fun claim(id: Int, name: String, now: Long, x: Double, z: Double) {
        if (id in seen || id in mine) return
        val i = catches.indexOfFirst {
            it.name == name && now - it.time <= 5_000 && (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) <= 64.0
        }
        if (i >= 0) {
            catches.removeAt(i)
            mine.add(id)
        }
    }

    fun oldestMine(now: Long, lifetime: Long): Pair<Seen, Long>? {
        val first = seen.filterKeys { it in mine }.values.minByOrNull { it.since } ?: return null
        return first to (first.since + lifetime - now).coerceAtLeast(0)
    }

    val count get() = seen.size

    fun clear() {
        seen.clear()
        mine.clear()
        catches.clear()
        full = false
    }

    /** Creature named on a health tag, e.g. "[Lv10] Sea Walker 100/100❤". */
    fun match(tag: String): String? =
        if (!tag.contains('❤')) null else patterns.firstOrNull { it.second.containsMatchIn(tag) }?.first

    /**
     * [nearby] maps tag entity id to creature name. A creature keeps its first-seen time while it
     * stays in range. Returns true when the count first reaches [warnAt].
     */
    fun update(nearby: Map<Int, String>, now: Long, warnAt: Int): Boolean {
        seen.keys.retainAll(nearby.keys)
        mine.retainAll(nearby.keys)
        for ((id, name) in nearby) seen.getOrPut(id) { Seen(name, now) }
        val wasFull = full
        full = seen.size >= warnAt
        return full && !wasFull
    }

    /** The oldest creature and the milliseconds left before it despawns. */
    fun oldest(now: Long, lifetime: Long): Pair<Seen, Long>? {
        val first = seen.values.minByOrNull { it.since } ?: return null
        return first to (first.since + lifetime - now).coerceAtLeast(0)
    }
}
