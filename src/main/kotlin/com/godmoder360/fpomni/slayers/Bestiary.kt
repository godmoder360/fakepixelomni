package com.godmoder360.fpomni.slayers

/** Bestiary GUI and chat parsing, plus the "closest next tier" ranking. */
object Bestiary {
    data class Family(val name: String, val tier: Int, val current: Long, val needed: Long) {
        val fraction: Double get() = if (needed <= 0) 0.0 else (current.toDouble() / needed).coerceAtMost(1.0)
        val remaining: Long get() = (needed - current).coerceAtLeast(0)
    }

    private val TITLE = Regex("^(.+?)(?: ([IVXLC]+|\\d+))?$")
    private val FRACTION = Regex("([\\d,.]+[kKmM]?)/([\\d,.]+[kKmM]?)\\s*$")
    private val LEVEL_UP get() = com.godmoder360.fpomni.core.Patterns["bestiary.levelup"]

    private fun roman(s: String) = com.godmoder360.fpomni.dungeons.DungeonParse.roman(s)

    private fun number(s: String) = com.godmoder360.fpomni.data.Numbers.parse(s)?.toLong()

    /** A mob icon in a Bestiary page: "Crypt Ghoul XV" with "Progress to Tier XVI" and "455/1,000". */
    fun item(name: String, lore: List<String>): Family? {
        val at = lore.indexOfFirst { it.trim().startsWith("Progress to Tier") }
        if (at < 0) return null
        val m = lore.drop(at).take(3).firstNotNullOfOrNull { FRACTION.find(it.trim()) } ?: return null
        val title = TITLE.find(name.trim()) ?: return null
        val current = number(m.groupValues[1]) ?: return null
        val needed = number(m.groupValues[2]) ?: return null
        return Family(title.groupValues[1], roman(title.groupValues[2]), current, needed)
    }

    fun levelUp(line: String): Pair<String, Int>? =
        LEVEL_UP.find(line)?.let { it.groupValues[1] to roman(it.groupValues[2]) }

    fun closest(families: Collection<Family>, count: Int = 3): List<Family> =
        families.filter { it.remaining > 0 }.sortedWith(compareBy<Family>({ -it.fraction }, { it.remaining })).take(count)

    /** Family named in a mob's name tag; the longest name wins ("Zombie Villager" over "Zombie"). */
    fun matchTag(tag: String, names: Collection<String>): String? =
        names.filter { Regex("(?<![A-Za-z])${Regex.escape(it)}(?![A-Za-z])").containsMatchIn(tag) }.maxByOrNull { it.length }
}
