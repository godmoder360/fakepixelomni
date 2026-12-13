package com.godmoder360.fpomni.crimson

/** Faction quest and Dojo parsing and rules. */
object CrimsonLogic {
    data class Task(val name: String, val amount: Int, val done: Boolean)

    private val TASK get() = com.godmoder360.fpomni.core.Patterns["crimson.task"]
    private val TEST = Regex("Test of (Force|Stamina|Mastery|Discipline|Swiftness|Control|Tenacity)")
    private val CHALLENGE get() = com.godmoder360.fpomni.core.Patterns["crimson.challenge"]
    private val SCORE = Regex("^Your Rank: \\S+ \\((\\d+)\\)")

    val BELTS = listOf("White" to 0, "Yellow" to 1000, "Green" to 2000, "Blue" to 3000, "Brown" to 4000, "Black" to 6000)

    val TIPS = mapOf(
        "Force" to "Hit zombies with positive points; leave the red ones",
        "Stamina" to "Line up with the outlined opening in the next wall",
        "Mastery" to "Shoot each block while it is yellow, before it turns red",
        "Discipline" to "Match your sword to the zombie's helmet before hitting",
        "Swiftness" to "Jump to the block marked Next",
        "Control" to "Hold your crosshair inside the marked box",
        "Tenacity" to "Red fireballs are about to hit you"
    )

    /** Quests listed under "Faction Quests:" in the tab list. */
    fun tasks(tab: List<String>): List<Task> {
        val at = tab.indexOfFirst { it.trim().startsWith("Faction Quests") }
        if (at < 0) return emptyList()
        val out = ArrayList<Task>()
        for (line in tab.drop(at + 1)) {
            val m = TASK.find(line.trim()) ?: break
            out.add(Task(m.groupValues[2], m.groupValues[3].toIntOrNull() ?: 1, m.groupValues[1] == "✔"))
        }
        return out
    }

    fun activeTest(sidebar: List<String>): String? =
        sidebar.firstNotNullOfOrNull { CHALLENGE.find(it.trim())?.groupValues?.get(1) }

    /** A Dojo menu icon: "Test of Force" with "Your Rank: A (850)". */
    fun score(name: String, lore: List<String>): Pair<String, Int>? {
        val test = TEST.find(name)?.groupValues?.get(1) ?: return null
        val score = lore.firstNotNullOfOrNull { SCORE.find(it.trim())?.groupValues?.get(1)?.toIntOrNull() } ?: return null
        return test to score
    }

    fun belt(points: Int): String = BELTS.last { points >= it.second }.first

    fun nextBelt(points: Int): Pair<String, Int>? = BELTS.firstOrNull { it.second > points }?.let { it.first to it.second - points }

    /** Sword needed for a Discipline zombie, by the material of its helmet. */
    fun sword(helmetItem: String): String? = when (helmetItem) {
        "leather_helmet" -> "Wooden Sword"
        "iron_helmet" -> "Iron Sword"
        "golden_helmet" -> "Gold Sword"
        "diamond_helmet" -> "Diamond Sword"
        else -> null
    }
}
