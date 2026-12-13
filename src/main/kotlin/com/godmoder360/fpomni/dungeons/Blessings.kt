package com.godmoder360.fpomni.dungeons

import com.godmoder360.fpomni.core.Patterns
import com.google.gson.JsonObject

/** Tracks dungeon blessing levels and turns them into stat totals using data/blessings.json. */
class Blessings {
    data class Bonus(val flat: Double, val percent: Double)

    private val levels = LinkedHashMap<String, Int>()
    private val PATTERN get() = Patterns["blessing"]

    fun clear() = levels.clear()
    fun current(): Map<String, Int> = levels

    /** A pickup message adds its level to what is already held. */
    fun pickup(line: String): Boolean {
        if (!line.startsWith("DUNGEON BUFF!")) return false
        val m = PATTERN.find(line) ?: return false
        val type = m.groupValues[1]
        val level = DungeonParse.roman(m.groupValues[2].ifEmpty { "1" }).coerceAtLeast(1)
        levels[type] = (levels[type] ?: 0) + level
        return true
    }

    /** The tab footer lists exact totals, so it replaces what chat added up. */
    fun footer(footer: String) {
        for (m in PATTERN.findAll(footer)) {
            val level = DungeonParse.roman(m.groupValues[2])
            if (level > 0) levels[m.groupValues[1]] = level
        }
    }

    companion object {
        /** Buffs to blessings multiply: floor III and up, Paul, the Forbidden Blessing perk and Faker. */
        fun strength(floor: Int, paul: Boolean, forbidden: Int, faker: Int): Double =
            (if (floor >= 3) 1.2 else 1.0) * (if (paul) 1.25 else 1.0) * (1 + forbidden / 100.0) * (1 + faker / 100.0)

        private val FLOOR = Regex("\\((?:F|M)(\\d)\\)")
        fun floor(location: String): Int = FLOOR.find(location)?.groupValues?.get(1)?.toInt() ?: 0
    }

    /** Stat name to total bonus across every blessing held. [strength] is the combined buff to blessings. */
    fun stats(table: JsonObject, strength: Double = 1.0): Map<String, Bonus> {
        val out = LinkedHashMap<String, Bonus>()
        for ((type, level) in levels) {
            val stats = table.get(type)?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            for ((stat, v) in stats.entrySet()) {
                val o = v.asJsonObject
                val old = out[stat] ?: Bonus(0.0, 0.0)
                out[stat] = Bonus(
                    old.flat + level * strength * (o.get("flat")?.asDouble ?: 0.0),
                    old.percent + level * strength * (o.get("percent")?.asDouble ?: 0.0)
                )
            }
        }
        return out
    }
}
