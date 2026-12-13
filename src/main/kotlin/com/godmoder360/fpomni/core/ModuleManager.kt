package com.godmoder360.fpomni.core

object ModuleManager {
    private val list = LinkedHashMap<String, Module>()
    val modules: Collection<Module> get() = list.values

    fun add(module: Module) {
        require(module.id !in list) { "Duplicate module id ${module.id}" }
        list[module.id] = module
        module.register()
    }

    fun search(query: String, category: Category?): List<Module> {
        val q = query.trim().lowercase()
        return modules.filter { m ->
            (category == null || m.category == category) &&
                (q.isEmpty() || m.name.lowercase().contains(q) || m.description.lowercase().contains(q) ||
                    m.settings.any { it.name.lowercase().contains(q) })
        }
    }
}
