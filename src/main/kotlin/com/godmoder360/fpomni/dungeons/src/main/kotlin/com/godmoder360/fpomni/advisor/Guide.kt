package com.godmoder360.fpomni.advisor

import com.google.gson.JsonObject

/** Picks the next unfinished step of every area from what you own and your skill levels. */
class Guide(json: JsonObject) {
    class Step(val text: String, val done: List<String>, val buy: String?, val until: Int?, val min: Int)
    class Area(val name: String, val skill: String, val steps: List<Step>)
    class Advice(val area: String, val level: Int?, val step: Step?, val locked: Boolean)

    val areas: List<Area> = json.get("areas")?.takeIf { it.isJsonArray }?.asJsonArray?.map { a ->
        val o = a.asJsonObject
        Area(o.get("name").asString, o.get("skill").asString, o.getAsJsonArray("steps").map { s ->
            val step = s.asJsonObject
            Step(
                step.get("text").asString,
                step.getAsJsonArray("done")?.map { it.asString } ?: emptyList(),
                step.get("buy")?.asString,
                step.get("until")?.asInt,
                step.get("min")?.asInt ?: 0
            )
        })
    } ?: emptyList()

    /** Lowest skill first, since that is usually the cheapest progress. */
    fun advise(owned: Set<String>, skills: Map<String, Int>): List<Advice> = areas.map { area ->
        val level = skills[area.skill]
        fun finished(s: Step) = s.done.any { it in owned } || (s.until != null && (level ?: 0) >= s.until)
        // Owning something from a later step means the earlier ones are behind you.
        val reached = area.steps.indexOfLast { finished(it) }
        val next = area.steps.drop(reached + 1).firstOrNull()
        Advice(area.name, level, next, next != null && level != null && level < next.min)
    }.sortedWith(compareBy({ it.step == null }, { it.locked }, { it.level ?: 0 }))

    companion object {
        private val ROMAN = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50)
        private val SKILL = Regex("\\b(Combat|Mining|Farming|Foraging|Fishing|Catacombs) (\\d{1,2}|[IVXL]+)\\b")

        private fun number(text: String): Int {
            text.toIntOrNull()?.let { return it }
            var total = 0
            var high = 0
            for (c in text.reversed()) {
                val v = ROMAN[c] ?: return 0
                if (v < high) total -= v else {
                    total += v
                    high = v
                }
            }
            return total
        }

        /** "Mining XIV", "Catacombs 12" or "SKILL LEVEL UP Mining 24➜25" (the later number wins). */
        fun skill(text: String): Pair<String, Int>? {
            val match = SKILL.find(text) ?: return null
            val after = text.substring(match.range.last + 1).trimStart()
            var level = number(match.groupValues[2])
            if (after.startsWith("➜")) level = number(after.drop(1).trim().takeWhile { it.isLetterOrDigit() })
            return if (level > 0) match.groupValues[1].lowercase() to level else null
        }
    }
}
