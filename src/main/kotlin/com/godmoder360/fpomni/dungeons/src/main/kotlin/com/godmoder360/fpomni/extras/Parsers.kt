package com.godmoder360.fpomni.extras

/** Text parsing for the extra features, kept free of Minecraft classes. */
object Parsers {
    private val COORDS = Regex("(?i)\\bx: ?(-?\\d{1,5}),? ?y: ?(-?\\d{1,3}),? ?z: ?(-?\\d{1,5})")
    private val HEALTH = Regex("([\\d,]+)/([\\d,]+)❤")
    private val TIME = Regex("(\\d+)([dhms])")

    fun coords(line: String): Triple<Int, Int, Int>? = COORDS.find(line)?.let {
        Triple(it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt())
    }

    /** Current health as a fraction of maximum, from the action bar. */
    fun health(actionBar: String): Double? {
        val m = HEALTH.find(actionBar) ?: return null
        val now = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        val max = m.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
        return if (max > 0) now / max else null
    }

    /** "90s", "1h30m" or a plain number of minutes; at most 30 days. */
    fun seconds(text: String): Long? {
        val t = text.lowercase()
        val total = if (t.isNotEmpty() && t.all { it.isDigit() }) {
            (t.toLongOrNull() ?: return null) * 60
        } else {
            if (!t.matches(Regex("(\\d+[dhms])+"))) return null
            TIME.findAll(t).sumOf { m ->
                val n = m.groupValues[1].toLongOrNull() ?: return null
                n * when (m.groupValues[2]) {
                    "d" -> 86_400L
                    "h" -> 3_600L
                    "m" -> 60L
                    else -> 1L
                }
            }
        }
        return total.takeIf { it in 1..2_592_000L }
    }

    fun isOwnDeath(line: String) = line.trim().startsWith("☠ You ")
}
