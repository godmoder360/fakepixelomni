package com.godmoder360.fpomni.core

object Text {
    private val FORMATTING = Regex("§.")

    fun strip(s: String): String = FORMATTING.replace(s, "")

    /** 3725 seconds -> "1h 2m 5s". */
    fun duration(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0)
        val d = s / 86400
        val h = s % 86400 / 3600
        val m = s % 3600 / 60
        return when {
            d > 0 -> "${d}d ${h}h ${m}m"
            h > 0 -> "${h}h ${m}m ${s % 60}s"
            m > 0 -> "${m}m ${s % 60}s"
            else -> "${s}s"
        }
    }
}
