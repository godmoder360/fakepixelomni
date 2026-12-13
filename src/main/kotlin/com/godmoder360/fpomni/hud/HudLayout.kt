package com.godmoder360.fpomni.hud

import kotlin.math.abs
import kotlin.math.roundToInt

/** Placement maths, free of Minecraft classes. */
object HudLayout {
    /**
     * Positions are stored as a fraction of the free space (screen minus element), so an
     * element stays on screen after a resolution or GUI scale change.
     */
    fun toPixel(fraction: Float, size: Int, screen: Int): Int =
        ((screen - size).coerceAtLeast(0) * fraction.coerceIn(0f, 1f)).roundToInt()

    fun toFraction(pixel: Int, size: Int, screen: Int): Float {
        val free = screen - size
        return if (free <= 0) 0f else (pixel.toFloat() / free).coerceIn(0f, 1f)
    }

    /** [guide] is the screen coordinate of the line snapped to, or null for grid / no snap. */
    data class Snap(val position: Int, val guide: Int?)

    /**
     * Snaps one axis. Edges and centre of the element are matched against [targets]
     * (screen edges, centre, other elements); otherwise it rounds to [grid] (0 = off).
     */
    fun snap(position: Int, size: Int, screen: Int, targets: List<Int>, threshold: Int, grid: Int): Snap {
        var best: Snap? = null
        var bestDistance = threshold + 1
        for (target in targets) {
            for (offset in intArrayOf(0, size / 2, size)) {
                val distance = abs(position + offset - target)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = Snap(target - offset, target)
                }
            }
        }
        val result = best ?: Snap(if (grid > 0) (position.toFloat() / grid).roundToInt() * grid else position, null)
        val max = (screen - size).coerceAtLeast(0)
        val clamped = result.position.coerceIn(0, max)
        return if (clamped == result.position) result else Snap(clamped, null)
    }
}
