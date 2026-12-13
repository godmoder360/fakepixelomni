package com.godmoder360.fpomni.mining

import com.google.gson.JsonObject

/** Perk cost curves from the bundled constants/hotmlayout.json. */
object HotmMath {
    class Perk(val name: String, val maxLevel: Int, private val powder: String, private val cost: String) {
        /** Powder needed to go from [level] to the next one, or null if the formula is unknown. */
        fun cost(level: Int): Long? {
            POW.matchEntire(cost)?.let {
                return Math.pow(level + it.groupValues[1].toDouble(), it.groupValues[2].toDouble()).toLong()
            }
            LIST.matchEntire(cost)?.let { m ->
                return m.groupValues[1].trim().split(" ").getOrNull(level)?.toLongOrNull()
            }
            return if (cost == "0" || cost.isEmpty()) 0L else null
        }

        /** Core of the Mountain changes powder type as it levels. */
        fun powderAt(level: Int): String = when {
            !powder.startsWith("(") -> powder.lowercase().replaceFirstChar { it.uppercase() }
            level < 4 -> "Mithril"
            level < 8 -> "Gemstone"
            else -> "Glacite"
        }

        /** Powder by type from [level] to max. */
        fun toMax(level: Int): Map<String, Long>? {
            val out = LinkedHashMap<String, Long>()
            for (l in level.coerceAtLeast(1) until maxLevel) {
                val c = cost(l) ?: return null
                out[powderAt(l)] = (out[powderAt(l)] ?: 0L) + c
            }
            return out
        }
    }

    private val POW = Regex("\\(pow \\(\\+ level (\\d+)\\) ([\\d.]+)\\)")
    private val LIST = Regex("\\(list\\.at \\(list\\.new ([\\d ]+)\\) level\\)")
    private val LEVEL = Regex("^(?:§.)*§(.)Level (\\d+)")

    fun perks(layout: JsonObject): Map<String, Perk> {
        val perks = layout.getAsJsonObject("hotm")?.getAsJsonObject("perks") ?: return emptyMap()
        return perks.entrySet().associate { (_, v) ->
            val o = v.asJsonObject
            val perk = Perk(
                o.get("name").asString, o.get("maxLevel").asInt,
                o.get("powder")?.asString ?: "", o.get("cost")?.asString ?: ""
            )
            perk.name.lowercase() to perk
        }
    }

    /** Real level from a formatted "Level N" lore line; a blue number includes the Blue Egg's +1. */
    fun level(formattedLine: String): Int? {
        val m = LEVEL.find(formattedLine) ?: Regex("Level (\\d+)").find(formattedLine)?.let {
            return it.groupValues[1].toInt()
        } ?: return null
        val shown = m.groupValues[2].toInt()
        return if (m.groupValues[1] == "b") (shown - 1).coerceAtLeast(1) else shown
    }
}
