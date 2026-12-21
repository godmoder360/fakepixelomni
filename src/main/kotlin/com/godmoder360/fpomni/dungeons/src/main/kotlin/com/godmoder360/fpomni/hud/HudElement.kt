package com.godmoder360.fpomni.hud

/**
 * A movable piece of the overlay. [draw] uses local coordinates starting at 0,0;
 * position and scale are applied by [HudManager].
 */
abstract class HudElement(val id: String, val title: String, val defaultX: Float, val defaultY: Float) {
    var x = defaultX
    var y = defaultY
    var scale = 1f

    /** Whether there is something to show right now. */
    open fun visible(): Boolean = true

    /** Whether the owning feature is switched on; hidden ones are left out of the editor. */
    open fun enabled(): Boolean = true

    abstract fun width(editing: Boolean): Int
    abstract fun height(editing: Boolean): Int
    abstract fun draw(editing: Boolean)

    /** Own size times the overall size from HUD Style. */
    val effectiveScale: Float get() = scale * HudManager.globalScale()

    fun scaledWidth(editing: Boolean) = Math.round(width(editing) * effectiveScale)
    fun scaledHeight(editing: Boolean) = Math.round(height(editing) * effectiveScale)

    fun resetPosition() {
        x = defaultX
        y = defaultY
        scale = 1f
    }
}
