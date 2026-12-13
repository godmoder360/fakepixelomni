package com.godmoder360.fpomni.dungeons

import com.godmoder360.fpomni.core.Patterns

/** Pure text parsing for dungeon screens. Formats are Hypixel-style and unverified on Fakepixel. */
object DungeonParse {
    val CLASSES = listOf("Healer", "Mage", "Berserk", "Archer", "Tank")

    data class TabEntry(val name: String, val cls: String?, val level: Int, val dead: Boolean)
    data class SidebarEntry(val name: String, val cls: String, val health: Long?, val dead: Boolean)
    data class Member(val name: String, val cls: String, val level: Int)
    data class Listing(val members: List<Member>, val requiredCata: Int, val requiredClass: Int, val blocked: Boolean)

    private val TAB get() = Patterns["dungeon.tab"]
    private val SIDE get() = Patterns["dungeon.sidebar"]
    private val LISTED get() = Patterns["finder.member"]
    private val CATA get() = Patterns["finder.cata"]
    private val CLASS_REQ get() = Patterns["finder.classreq"]
    private val JOIN_FINDER get() = Patterns["join.finder"]
    private val JOIN get() = Patterns["join.party"]

    fun roman(s: String): Int {
        s.toIntOrNull()?.let { return it }
        val values = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100)
        var total = 0
        var previous = 0
        for (c in s.reversed()) {
            val v = values[c] ?: return 0
            if (v < previous) total -= v else total += v
            previous = v
        }
        return total
    }

    fun tab(line: String): TabEntry? {
        val g = TAB.find(line.trim())?.groupValues ?: return null
        val dead = g[2] == "DEAD"
        return TabEntry(g[1], if (dead) null else g[2], roman(g[3]), dead)
    }

    fun sidebar(line: String): SidebarEntry? {
        val g = SIDE.find(line.trim())?.groupValues ?: return null
        val cls = CLASSES.first { it[0].toString() == g[1] }
        return SidebarEntry(g[2], cls, g[3].replace(",", "").toLongOrNull(), g[4].isNotEmpty())
    }

    fun listing(lore: List<String>): Listing? {
        val members = lore.mapNotNull { line ->
            LISTED.find(line)?.let { Member(it.groupValues[1], it.groupValues[2], it.groupValues[3].toInt()) }
        }
        if (members.isEmpty()) return null
        fun first(r: Regex) = lore.firstNotNullOfOrNull { r.find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: 0
        return Listing(
            members, first(CATA), first(CLASS_REQ),
            lore.any { it.trim().startsWith("Requires Catacombs Level") || it.trim().startsWith("Requires a Class at Level") }
        )
    }

    /** A joiner announced by chat; class and level are unknown for plain /party joins. */
    fun joined(line: String): Triple<String, String?, Int>? {
        JOIN_FINDER.find(line)?.let { return Triple(it.groupValues[1], it.groupValues[2], it.groupValues[3].toInt()) }
        JOIN.find(line)?.let { return Triple(it.groupValues[1], null, 0) }
        return null
    }
}

/** The user's party filter. */
data class PartyRules(
    val duplicatesAreRed: Boolean,
    val needTank: Boolean,
    val needHealer: Boolean,
    val minClassLevel: Int,
    val minCataLevel: Int
) {
    enum class Grade(val argb: Int) { GREEN(0x8000C000.toInt()), YELLOW(0x80D0B000.toInt()), RED(0x80D00000.toInt()) }

    data class Verdict(val grade: Grade, val reasons: List<String>)

    fun grade(listing: DungeonParse.Listing): Verdict {
        val red = ArrayList<String>()
        val yellow = ArrayList<String>()
        if (listing.blocked) red.add("You do not meet the requirement")
        val duplicates = listing.members.groupingBy { it.cls }.eachCount().filter { it.value > 1 }.keys
        if (duplicates.isNotEmpty()) (if (duplicatesAreRed) red else yellow).add("Duplicate ${duplicates.joinToString()}")
        listing.members.filter { it.level < minClassLevel }.forEach { red.add("${it.name} ${it.cls} ${it.level} < $minClassLevel") }
        if (listing.requiredCata < minCataLevel) yellow.add("Cata requirement ${listing.requiredCata} < $minCataLevel")
        if (needTank && listing.members.none { it.cls == "Tank" }) yellow.add("No Tank")
        if (needHealer && listing.members.none { it.cls == "Healer" }) yellow.add("No Healer")
        val grade = when {
            red.isNotEmpty() -> Grade.RED
            yellow.isNotEmpty() -> Grade.YELLOW
            else -> Grade.GREEN
        }
        return Verdict(grade, red + yellow)
    }
}
