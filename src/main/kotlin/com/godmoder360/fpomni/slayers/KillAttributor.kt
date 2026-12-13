package com.godmoder360.fpomni.slayers

/**
 * Credits ranged, ability and magic kills: a mob that died at about the moment your Combat XP
 * rose was yours. Deaths and XP gains are matched in either order.
 */
class KillAttributor(private val window: Long = 1_500L) {
    private class Death(val id: Int, val family: String, val time: Long)

    private val deaths = ArrayList<Death>()
    private var xpAt = Long.MIN_VALUE / 2
    private var progress = ""
    private val counted = LinkedHashSet<Int>()

    fun clear() {
        deaths.clear()
        counted.clear()
        xpAt = Long.MIN_VALUE / 2
    }

    /** True the first time an entity is credited, so melee and XP matching never count twice. */
    fun claim(id: Int): Boolean {
        if (!counted.add(id)) return false
        if (counted.size > 500) counted.remove(counted.first())
        return true
    }

    /** A tracked mob died. Returns its family if it can be credited already. */
    fun died(id: Int, family: String, now: Long): String? {
        if (now - xpAt <= window) return if (claim(id)) family else null
        deaths.add(Death(id, family, now))
        return null
    }

    /**
     * The action bar repeats the same XP text for a while, so only a change in [newProgress]
     * counts as a new gain. Returns the families of deaths that were waiting for it.
     */
    fun xp(newProgress: String, now: Long): List<String> {
        if (newProgress == progress) return emptyList()
        progress = newProgress
        xpAt = now
        val out = deaths.filter { now - it.time <= window && claim(it.id) }.map { it.family }
        deaths.clear()
        return out
    }
}
