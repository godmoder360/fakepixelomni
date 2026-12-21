package com.godmoder360.fpomni.core

/** Everything that keeps a running total registers here, so `/fpomni reset <name>` can clear it. */
object Resets {
    private val actions = LinkedHashMap<String, () -> Unit>()

    fun register(name: String, action: () -> Unit) {
        actions[name] = action
    }

    fun names(): List<String> = actions.keys.toList()

    /** Runs one reset by name, or every one for "all". False if the name is unknown. */
    fun run(name: String): Boolean {
        if (name == "all") {
            actions.values.forEach { it() }
            return true
        }
        val action = actions[name] ?: return false
        action()
        return true
    }
}
