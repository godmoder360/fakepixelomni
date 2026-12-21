package com.godmoder360.fpomni.slayers

import com.godmoder360.fpomni.core.Patterns

/** Quest progress read from the sidebar, with rolling averages. Times are in milliseconds. */
class SlayerTracker {
    data class Quest(val boss: String, val tier: Int, val xp: Long, val needed: Long, val bossAlive: Boolean)

    var quest: Quest? = null
        private set
    private val gains = ArrayList<Long>()
    private val cycles = ArrayList<Long>()
    private var startedAt = 0L
    private var spawnedAt = 0L
    var lastSpawnTime = 0L
        private set
    var lastKillTime = 0L
        private set
    var bossKills = 0
        private set

    val xpPerKill: Double get() = if (gains.isEmpty()) 0.0 else gains.average()
    val averageCycle: Long get() = if (cycles.isEmpty()) 0L else cycles.average().toLong()

    /** Mobs still to kill, or null until at least one kill has been measured. */
    val mobsLeft: Long?
        get() {
            val q = quest ?: return null
            if (q.bossAlive || xpPerKill <= 0) return null
            return Math.ceil((q.needed - q.xp) / xpPerKill).toLong().coerceAtLeast(0)
        }

    fun reset() {
        quest = null
        gains.clear()
        cycles.clear()
        startedAt = 0L
        spawnedAt = 0L
        lastSpawnTime = 0L
        lastKillTime = 0L
        bossKills = 0
    }

    fun update(sidebar: List<String>, now: Long) {
        val parsed = parse(sidebar)
        val old = quest
        if (parsed == null) {
            quest = null
            return
        }
        if (old == null || old.boss != parsed.boss || old.tier != parsed.tier) {
            gains.clear()
            startedAt = now
            spawnedAt = 0L
        } else if (!parsed.bossAlive && parsed.xp > old.xp) {
            gains.add(parsed.xp - old.xp)
            if (gains.size > 20) gains.removeAt(0)
        }
        if (parsed.bossAlive && old?.bossAlive != true) spawnedAt = now
        // A fresh bar on the same quest type means a new quest was started.
        if (old != null && !parsed.bossAlive && (old.bossAlive || parsed.xp < old.xp)) {
            startedAt = now
            spawnedAt = 0L
        }
        quest = parsed
    }

    /** Call on "SLAYER QUEST COMPLETE!". */
    fun completed(now: Long) {
        bossKills++
        if (startedAt > 0 && spawnedAt >= startedAt) {
            lastSpawnTime = spawnedAt - startedAt
            lastKillTime = now - spawnedAt
            cycles.add(now - startedAt)
            if (cycles.size > 10) cycles.removeAt(0)
        }
        startedAt = now
        spawnedAt = 0L
    }

    companion object {
        private val BOSS get() = Patterns["slayer.boss"]
        private val PROGRESS get() = Patterns["slayer.progress"]
        private val ROMAN = listOf("", "I", "II", "III", "IV", "V")

        private fun number(s: String): Long? {
            val t = s.replace(",", "")
            val scale = when (t.lastOrNull()?.lowercaseChar()) {
                'k' -> 1_000.0
                'm' -> 1_000_000.0
                else -> 1.0
            }
            return (if (scale == 1.0) t else t.dropLast(1)).toDoubleOrNull()?.let { (it * scale).toLong() }
        }

        fun parse(sidebar: List<String>): Quest? {
            val lines = sidebar.map { it.filter { c -> c.code in 32..126 }.trim() }
            val at = lines.indexOfFirst { it == "Slayer Quest" }
            if (at < 0) return null
            val rest = lines.drop(at + 1).take(4)
            val boss = rest.firstNotNullOfOrNull { BOSS.find(it) } ?: return null
            val progress = rest.firstNotNullOfOrNull { PROGRESS.find(it) }
            val alive = rest.any { it.startsWith("Slay the boss") }
            if (progress == null && !alive) return null
            return Quest(
                boss.groupValues[1], ROMAN.indexOf(boss.groupValues[2]),
                progress?.let { number(it.groupValues[1]) } ?: 0, progress?.let { number(it.groupValues[2]) } ?: 0, alive
            )
        }

        /** Slayer XP one boss of a tier gives, which is also what fills the RNG meter. */
        fun slayerXp(tier: Int): Long = listOf(0L, 5L, 25L, 100L, 500L, 1500L).getOrElse(tier) { 0L }
    }
}
