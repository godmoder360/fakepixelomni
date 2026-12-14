package com.godmoder360.fpomni.dungeons

import java.util.PriorityQueue

/** Cheapest way from one standing position to another when blocks can be dug. No Minecraft types. */
object BreakerRouter {
    enum class Cell { AIR, BREAKABLE, BLOCKED }

    data class P(val x: Int, val y: Int, val z: Int) {
        fun add(dx: Int, dy: Int, dz: Int) = P(x + dx, y + dy, z + dz)
    }

    /** [feet] is where you stand at each step; [breaks] the blocks to dig, in order. */
    class Route(val feet: List<P>, val breaks: List<P>)

    private class Node(val at: P, val cost: Double, val from: Node?, val dug: List<P>) : Comparable<Node> {
        override fun compareTo(other: Node) = cost.compareTo(other.cost)
    }

    private const val MARGIN = 10
    private const val LIMIT = 60_000
    private val SIDES = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

    /** Where you stand for a marked block: on top if there is headroom, otherwise in it. */
    fun feet(mark: P, cell: (P) -> Cell): P {
        val up = mark.add(0, 1, 0)
        return if (cell(mark) != Cell.AIR && cell(up) == Cell.AIR && cell(mark.add(0, 2, 0)) == Cell.AIR) up else mark
    }

    fun find(start: P, goal: P, cell: (P) -> Cell): Route? {
        fun inside(p: P) = p.x >= minOf(start.x, goal.x) - MARGIN && p.x <= maxOf(start.x, goal.x) + MARGIN &&
            p.y >= minOf(start.y, goal.y) - MARGIN && p.y <= maxOf(start.y, goal.y) + MARGIN &&
            p.z >= minOf(start.z, goal.z) - MARGIN && p.z <= maxOf(start.z, goal.z) + MARGIN

        val queue = PriorityQueue<Node>()
        val best = HashMap<P, Double>()
        queue.add(Node(start, 0.0, null, emptyList()))
        best[start] = 0.0
        var seen = 0
        while (queue.isNotEmpty() && seen++ < LIMIT) {
            val node = queue.poll()
            val f = node.at
            if (node.cost > best.getValue(f)) continue
            if (f == goal) return rebuild(node)

            /** Move into [to], digging [body]; then fall until something is underfoot. */
            fun move(to: P, body: List<P>, extra: Double) {
                if (body.any { cell(it) == Cell.BLOCKED }) return
                val dug = body.filter { cell(it) == Cell.BREAKABLE }
                var land = to
                var fall = 0
                while (land != goal && cell(land.add(0, -1, 0)) == Cell.AIR && inside(land)) {
                    land = land.add(0, -1, 0)
                    fall++
                }
                if (!inside(land)) return
                val cost = node.cost + 1.0 + extra + dug.size * 1.2 + fall * 0.3
                if (cost < (best[land] ?: Double.MAX_VALUE)) {
                    best[land] = cost
                    queue.add(Node(land, cost, node, dug))
                }
            }

            for ((dx, dz) in SIDES) {
                val side = f.add(dx, 0, dz)
                val head = side.add(0, 1, 0)
                move(side, listOf(head, side), 0.0)
                // Dig a stair down.
                if (cell(side.add(0, -1, 0)) != Cell.AIR) {
                    move(side.add(0, -1, 0), listOf(head, side, side.add(0, -1, 0)), 0.2)
                }
                // Jump up one, which needs something to land on.
                if (cell(side) != Cell.AIR) {
                    move(side.add(0, 1, 0), listOf(f.add(0, 2, 0), side.add(0, 2, 0), head), 0.3)
                }
            }
            val below = f.add(0, -1, 0)
            move(below, listOf(below), 0.2)
        }
        return null
    }

    private fun rebuild(end: Node): Route {
        val chain = generateSequence(end) { it.from }.toList().asReversed()
        return Route(chain.map { it.at }, chain.flatMap { it.dug }.distinct())
    }
}
