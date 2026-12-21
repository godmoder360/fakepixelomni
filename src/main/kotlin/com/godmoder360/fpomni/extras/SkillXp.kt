package com.godmoder360.fpomni.extras

/** Skill XP gained and XP per hour, read from the action bar. Free of Minecraft classes. */
class SkillXp {
    class Skill {
        var total = 0.0
        var activeMs = 0L
        var last = 0L
        var progress: Double? = null
        val perHour: Double get() = if (activeMs <= 0) 0.0 else total / (activeMs / 3_600_000.0)
    }

    val skills = LinkedHashMap<String, Skill>()
    var current = ""
        private set
    private var lastText = ""
    private var lastTextAt = 0L

    private fun number(s: String) = s.replace(",", "").toDoubleOrNull()

    /**
     * [regex] groups: 1 = amount, 2 = skill, 3 = XP into the level (may be empty).
     * Time with no gain for [idleMs] is not counted, so a break does not lower the rate.
     */
    fun feed(line: String, now: Long, regex: Regex, idleMs: Long): Boolean {
        val m = regex.find(line) ?: return false
        val amount = number(m.groupValues[1]) ?: return false
        val name = m.groupValues[2]
        val skill = skills.getOrPut(name) { Skill() }
        val progress = m.groupValues.getOrNull(3)?.takeIf { it.isNotEmpty() }?.let { number(it) }
        val before = skill.progress
        val gain = if (progress != null && before != null) {
            val d = progress - before
            // A drop means a level-up; a huge jump means messages were missed.
            if (d == 0.0) 0.0 else if (d < 0 || d > amount * 20) amount else d
        } else if (line == lastText && now - lastTextAt < 1_500) 0.0 else amount
        skill.progress = progress
        lastText = line
        lastTextAt = now
        if (gain <= 0) return false
        if (skill.last > 0 && now - skill.last <= idleMs) skill.activeMs += now - skill.last
        skill.last = now
        skill.total += gain
        current = name
        return true
    }

    fun reset() {
        skills.clear()
        current = ""
        lastText = ""
    }
}
