package com.godmoder360.fpomni.hud

/** Coloured backgrounds behind GUI slots. MixinGuiContainer asks for each slot it draws. */
object SlotHighlights {
    private val providers = ArrayList<(Int) -> Int?>()

    /** [provider] maps a slot number to an ARGB colour, or null for none. */
    fun add(provider: (Int) -> Int?) {
        providers.add(provider)
    }

    @JvmStatic
    fun colorFor(slotNumber: Int): Int = providers.firstNotNullOfOrNull { it(slotNumber) } ?: 0
}
