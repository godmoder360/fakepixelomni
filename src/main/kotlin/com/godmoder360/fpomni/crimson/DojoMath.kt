package com.godmoder360.fpomni.crimson

/** Geometry behind the Stamina and Tenacity guides. */
object DojoMath {
    data class Cell(val x: Int, val y: Int, val z: Int)

    /**
     * The openings in the nearest wall around (x, y, z), where y is the feet. A wall is a mostly
     * solid slice, 7 wide and 3 high, that still has a hole. [ahead] limits how far to look.
     */
    fun gaps(x: Int, y: Int, z: Int, ahead: Int = 12, solid: (Int, Int, Int) -> Boolean): List<Cell> {
        val directions = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for (distance in 1..ahead) {
            for ((dx, dz) in directions) {
                val open = ArrayList<Cell>()
                var filled = 0
                for (side in -3..3) for (height in 0..2) {
                    val cx = x + dx * distance + dz * side
                    val cz = z + dz * distance + dx * side
                    if (solid(cx, y + height, cz)) filled++ else open.add(Cell(cx, y + height, cz))
                }
                if (filled >= 13 && open.isNotEmpty()) return open
            }
        }
        return emptyList()
    }

    /**
     * How close a projectile at p moving v per tick will pass to the target t, or null if it is
     * moving away or arrives later than [ticks].
     */
    fun closestApproach(px: Double, py: Double, pz: Double, vx: Double, vy: Double, vz: Double,
                        tx: Double, ty: Double, tz: Double, ticks: Double = 30.0): Double? {
        val speed = vx * vx + vy * vy + vz * vz
        if (speed < 1e-6) return null
        val when_ = ((tx - px) * vx + (ty - py) * vy + (tz - pz) * vz) / speed
        if (when_ < 0 || when_ > ticks) return null
        val dx = px + vx * when_ - tx
        val dy = py + vy * when_ - ty
        val dz = pz + vz * when_ - tz
        return Math.sqrt(dx * dx + dy * dy + dz * dz)
    }
}
