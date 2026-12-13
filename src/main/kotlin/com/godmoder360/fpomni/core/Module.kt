package com.godmoder360.fpomni.core

import com.godmoder360.fpomni.config.Setting
import com.godmoder360.fpomni.config.Toggle

enum class Category(val title: String) {
    GENERAL("General"), DUNGEONS("Dungeons"), SLAYERS("Slayers"), MINING("Mining"),
    FISHING("Fishing"), CRIMSON("Crimson Isle"), INVENTORY("Inventory"), SOCIAL("Social")
}

/** Base class of every feature. */
abstract class Module(
    val id: String,
    val name: String,
    val category: Category,
    val description: String,
    enabledByDefault: Boolean = true
) {
    val enabled = Toggle("enabled", "Enabled", "Turn this feature on or off", enabledByDefault)
    private val ownSettings = ArrayList<Setting<*>>()
    val settings: List<Setting<*>> get() = ownSettings

    /** Settings including the on/off switch, in save order. */
    val allSettings: List<Setting<*>> get() = listOf<Setting<*>>(enabled) + ownSettings

    protected fun <S : Setting<*>> setting(s: S): S {
        require(s.key != "enabled" && ownSettings.none { it.key == s.key }) { "Duplicate setting ${s.key} in $id" }
        ownSettings.add(s)
        return s
    }

    /** Subscribe to events. Handlers only run while the module is enabled. */
    protected inline fun <reified E : Any> on(noinline handler: (E) -> Unit) =
        Bus.instance.subscribe(E::class.java, id, { enabled.value }, handler)

    /** Called once when added to [ModuleManager]. */
    open fun register() {}
}
