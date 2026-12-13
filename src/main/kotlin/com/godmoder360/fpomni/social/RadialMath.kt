package com.godmoder360.fpomni.social

object RadialMath {
    /**
     * Which of [count] slices the offset from the centre points at, or -1 inside the dead
     * zone. Slice 0 is centred straight up and they run clockwise (screen y points down).
     */
    fun sector(dx: Double, dy: Double, count: Int, deadZone: Double): Int {
        if (count <= 0 || dx * dx + dy * dy < deadZone * deadZone) return -1
        val turn = (Math.atan2(dx, -dy) / (2 * Math.PI) + 1.0) % 1.0
        return Math.floor(turn * count + 0.5).toInt() % count
    }
}
