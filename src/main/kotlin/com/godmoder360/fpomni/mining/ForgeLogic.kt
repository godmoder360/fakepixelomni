package com.godmoder360.fpomni.mining

/** Reads Forge GUI slots. */
object ForgeLogic {
    data class Entry(val name: String, val end: Long)

    private val PART = Regex("(\\d+)\\s*([dhms])")

    fun duration(text: String): Long? {
        var total = 0L
        var found = false
        for (m in PART.findAll(text)) {
            found = true
            total += m.groupValues[1].toLong() * when (m.groupValues[2]) {
                "d" -> 86_400_000L
                "h" -> 3_600_000L
                "m" -> 60_000L
                else -> 1000L
            }
        }
        return if (found) total else null
    }

    /** null when the slot is not running anything. */
    fun slot(itemName: String, lore: List<String>, now: Long): Entry? {
        val time = lore.firstOrNull { it.contains("Time Remaining:") } ?: return null
        val making = lore.firstOrNull { it.contains("Currently making:") }?.substringAfter("Currently making:")?.trim()
        val name = if (making.isNullOrEmpty()) itemName else making
        val status = time.substringAfter("Time Remaining:").trim()
        if (status.startsWith("Completed")) return Entry(name, now)
        return duration(status)?.let { Entry(name, now + it) }
    }
}
