package com.godmoder360.fpomni.advisor

/** Milestones in suggested order. [skill] is "" for Magical Power, null for a manual tick. */
object Progression {
    class Step(val text: String, val skill: String?, val target: Int)

    val STEPS = listOf(
        Step("Buy or craft cheap accessories until 50 Magical Power", "", 50),
        Step("Farming 10 (coins and health)", "Farming", 10),
        Step("Mining 12 (opens Dwarven Mines)", "Mining", 12),
        Step("Combat 12 (opens more combat areas)", "Combat", 12),
        Step("Build a first money maker (minion slots, farm or commissions)", null, 0),
        Step("Reach 150 Magical Power and pick an accessory power", "", 150),
        Step("Get a proper combat weapon and full armor set", null, 0),
        Step("Unlock the first Heart of the Mountain tiers through commissions", null, 0),
        Step("Combat 20", "Combat", 20),
        Step("Start dungeons with a chosen class", null, 0),
        Step("Reach 300 Magical Power", "", 300),
        Step("Enchanting 25 and upgrade weapon enchants", "Enchanting", 25),
        Step("Mining 30", "Mining", 30),
        Step("Build a Magic Find setup and save it as loadout 'mf'", null, 0),
        Step("Reach 500 Magical Power", "", 500)
    )

    fun done(index: Int, mp: Int, skills: Map<String, Int>, ticked: Set<Int>): Boolean {
        val step = STEPS[index]
        if (index in ticked) return true
        return when (step.skill) {
            null -> false
            "" -> mp >= step.target
            else -> (skills[step.skill] ?: 0) >= step.target
        }
    }

    private val SKILL = Regex("^(Farming|Mining|Combat|Foraging|Fishing|Enchanting|Alchemy|Taming) ([IVXL]+|\\d+)$")

    fun skill(itemName: String): Pair<String, Int>? {
        val m = SKILL.find(itemName.trim()) ?: return null
        val raw = m.groupValues[2]
        raw.toIntOrNull()?.let { return m.groupValues[1] to it }
        var total = 0
        var previous = 0
        for (c in raw.reversed()) {
            val v = when (c) { 'I' -> 1; 'V' -> 5; 'X' -> 10; else -> 50 }
            if (v < previous) total -= v else total += v
            previous = v
        }
        return m.groupValues[1] to total
    }
}
