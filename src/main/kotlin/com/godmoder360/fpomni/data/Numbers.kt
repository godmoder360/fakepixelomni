package com.godmoder360.fpomni.data

object Numbers {
    private val AMOUNT = Regex("([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*([kKmMbB])?(?![a-zA-Z])")
    private val AP = Regex("Accessory Power: \\+(\\d+)")

    /** "1,234.5" / "250k" / "1.5M" -> number; null if the text has no number. */
    fun parse(text: String): Double? {
        val m = AMOUNT.find(text) ?: return null
        val base = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        return base * when (m.groupValues[2].lowercase()) {
            "k" -> 1e3
            "m" -> 1e6
            "b" -> 1e9
            else -> 1.0
        }
    }

    fun coins(v: Double): String = when {
        Math.abs(v) >= 1e9 -> String.format("%.2fB", v / 1e9)
        Math.abs(v) >= 1e6 -> String.format("%.2fM", v / 1e6)
        Math.abs(v) >= 1e4 -> String.format("%.1fk", v / 1e3)
        v == Math.floor(v) -> v.toLong().toString()
        else -> String.format("%.1f", v)
    }

    fun accessoryPower(lore: List<String>): Int? =
        lore.firstNotNullOfOrNull { AP.find(it) }?.groupValues?.get(1)?.toInt()
}
