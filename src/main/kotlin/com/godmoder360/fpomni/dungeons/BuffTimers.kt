package com.godmoder360.fpomni.dungeons

/** Timed buffs: an optional wind-up, the active window, then an optional cooldown. */
class BuffTimers {
    enum class Phase { WINDUP, ACTIVE, COOLDOWN }

    class Timer(val label: String, val start: Long, val windup: Long, val active: Long, val cooldown: Long)

    data class State(val id: String, val label: String, val phase: Phase, val fraction: Float, val seconds: Double)

    private val timers = LinkedHashMap<String, Timer>()

    fun clear() = timers.clear()
    fun cancel(id: String) = timers.remove(id)

    /** Starts a buff unless it is still running or cooling down. Times are in milliseconds. */
    fun start(id: String, label: String, now: Long, windup: Long, active: Long, cooldown: Long): Boolean {
        val old = timers[id]
        if (old != null && now - old.start < maxOf(old.windup + old.active, old.cooldown)) return false
        timers[id] = Timer(label, now, windup, active, cooldown)
        return true
    }

    fun states(now: Long): List<State> = timers.entries.mapNotNull { (id, t) ->
        val age = now - t.start
        fun state(phase: Phase, left: Long, total: Long) = State(id, t.label, phase, left.toFloat() / total, left / 1000.0)
        when {
            age < t.windup -> state(Phase.WINDUP, t.windup - age, t.windup)
            age < t.windup + t.active -> state(Phase.ACTIVE, t.windup + t.active - age, t.active)
            age < t.cooldown -> state(Phase.COOLDOWN, t.cooldown - age, maxOf(1, t.cooldown - t.windup - t.active))
            else -> null
        }
    }
}
