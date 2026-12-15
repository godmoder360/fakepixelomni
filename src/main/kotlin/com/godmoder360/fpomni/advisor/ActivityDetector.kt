package com.godmoder360.fpomni.advisor

/** Turns single actions into "you are doing this now", so one stray hit never triggers a warning. */
class ActivityDetector {
    private val times = HashMap<Activity, ArrayDeque<Long>>()
    private val last = HashMap<Activity, Long>()

    /** Record one action; returns the activity once enough have happened recently. */
    fun action(activity: Activity, now: Long): Activity? {
        val queue = times.getOrPut(activity) { ArrayDeque() }
        queue.addLast(now)
        while (queue.isNotEmpty() && now - queue.first() > WINDOW) queue.removeFirst()
        val needed = if (activity == Activity.COMBAT) 8 else 5
        if (queue.size < needed) return null
        // Hitting a mob that gets in the way of gathering is not a switch to combat.
        if (activity == Activity.COMBAT && last.any { it.key.ordinal <= Activity.FISHING.ordinal && now - it.value < 60_000 }) return null
        last[activity] = now
        return activity
    }

    fun clear() {
        times.clear()
        last.clear()
    }

    private companion object {
        const val WINDOW = 15_000L
    }
}
