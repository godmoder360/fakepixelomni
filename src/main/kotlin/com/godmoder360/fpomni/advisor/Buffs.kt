package com.godmoder360.fpomni.advisor

/** Reads buff durations from the tab list footer (Hypixel's layout; unverified on Fakepixel). */
object Buffs {
    private val PART = Regex("(\\d+)\\s*([dhms])(?![a-z])")
    private const val GOD = "You have a God Potion active!"

    /** Seconds in "1d 2h 3m 4s"; null if the text has no duration. */
    fun seconds(text: String): Long? {
        val parts = PART.findAll(text).toList()
        if (parts.isEmpty()) return null
        return parts.sumOf { m ->
            m.groupValues[1].toLong() * when (m.groupValues[2]) {
                "d" -> 86_400L
                "h" -> 3_600L
                "m" -> 60L
                else -> 1L
            }
        }
    }

    fun remaining(footer: String): List<Pair<String, Long>> {
        val lines = footer.split('\n').map { it.trim() }
        val out = ArrayList<Pair<String, Long>>()
        lines.forEachIndexed { i, line ->
            if (line == "Cookie Buff") lines.getOrNull(i + 1)?.let(::seconds)?.let { out.add("Cookie Buff" to it) }
            if (line.startsWith(GOD)) seconds(line.removePrefix(GOD))?.let { out.add("God Potion" to it) }
        }
        return out
    }
}
