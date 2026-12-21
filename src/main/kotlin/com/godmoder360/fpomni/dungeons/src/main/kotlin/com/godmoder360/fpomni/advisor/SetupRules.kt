package com.godmoder360.fpomni.advisor

import com.google.gson.JsonObject

enum class Activity { MINING, FARMING, FORAGING, FISHING, COMBAT, SLAYER, DUNGEONS;
    val key get() = name.lowercase()
}

/** Flags only gear known to belong to another activity; unknown names are never flagged. */
class SetupRules(json: JsonObject) {
    private class Rule(val word: String, val suits: Set<String>)

    private fun rules(json: JsonObject, section: String): List<Rule> =
        json.get(section)?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet()?.flatMap { e ->
            val suits = e.key.split(",").map { it.trim() }.toSet()
            e.value.asJsonArray.map { Rule(it.asString, suits) }
        }?.sortedByDescending { it.word.length } ?: emptyList()

    private val pets = rules(json, "pets")
    private val armor = rules(json, "armor")
    private val tools = rules(json, "tools")

    val magicFind: List<String> = json.get("magicfind")?.takeIf { it.isJsonArray }?.asJsonArray?.map { it.asString } ?: emptyList()

    /** True when [name] is listed and none of its activities is [activity]. Longest match wins. */
    private fun wrong(list: List<Rule>, name: String, activity: Activity): Boolean {
        // Pad so entries such as " Rod" or "Melon " can anchor on a word edge.
        val padded = " $name "
        val rule = list.firstOrNull { padded.contains(it.word, ignoreCase = true) } ?: return false
        return activity.key !in rule.suits
    }

    fun problems(activity: Activity, pet: String?, armorNames: List<String>, held: String?): List<String> {
        val out = ArrayList<String>()
        if (!pet.isNullOrEmpty() && wrong(pets, pet, activity)) out.add("Pet $pet is not for ${activity.key}")
        val bad = armorNames.filter { wrong(armor, it, activity) }
        if (bad.isNotEmpty()) out.add("Armor not for ${activity.key}: ${bad.joinToString()}")
        if (held != null && wrong(tools, held, activity)) out.add("Holding $held while ${activity.key}")
        return out
    }
}
