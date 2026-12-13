package com.godmoder360.fpomni.core

/** Sub-commands of /fpomni. Modules register their own. */
object Commands {
    class Sub(val usage: String, val run: (args: List<String>, reply: (String) -> Unit) -> Unit)

    private val subs = LinkedHashMap<String, Sub>()

    fun register(name: String, usage: String, run: (List<String>, (String) -> Unit) -> Unit) {
        require(name !in subs) { "Duplicate command $name" }
        subs[name] = Sub(usage, run)
    }

    fun get(name: String): Sub? = subs[name]
    fun names(): List<String> = subs.keys.toList()
    fun usages(): List<String> = subs.values.map { it.usage }
}
