package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.data.ItemDatabase
import com.godmoder360.fpomni.data.Recipe

/** Recursive recipe breakdown that spends what you already own, level by level. */
class CraftingTree(private val db: ItemDatabase) {
    class Node(val id: String, val needed: Long, val owned: Long, val children: List<Node>)

    class Plan(val root: Node, val missing: Map<String, Long>)

    fun plan(id: String, quantity: Long, stock: Map<String, Long> = emptyMap()): Plan {
        val pool = HashMap(stock)
        val missing = LinkedHashMap<String, Long>()
        var nodes = 0

        fun resolve(item: String, need: Long, path: Set<String>, isRoot: Boolean): Node {
            // You are asking how to make the root, so copies you already have do not count.
            val owned = if (isRoot) 0L else minOf(pool[item] ?: 0L, need)
            if (owned > 0) pool[item] = (pool[item] ?: 0L) - owned
            val rest = need - owned
            val recipe = if (rest > 0 && path.size < MAX_DEPTH && nodes < MAX_NODES) choose(item, path) else null
            nodes++
            if (recipe == null) {
                if (rest > 0) missing[item] = (missing[item] ?: 0L) + rest
                return Node(item, need, owned, emptyList())
            }
            val crafts = (rest + recipe.output - 1) / recipe.output
            val children = recipe.inputs.map { (input, amount) -> resolve(input, amount * crafts, path + item, false) }
            val spare = crafts * recipe.output - rest
            if (spare > 0) pool[item] = (pool[item] ?: 0L) + spare
            return Node(item, need, owned, children)
        }

        return Plan(resolve(id, quantity.coerceAtLeast(1), emptySet(), true), missing)
    }

    /** First recipe that does not loop back and is not just unpacking a block. */
    fun choose(id: String, path: Set<String> = emptySet()): Recipe? =
        db[id]?.recipes?.firstOrNull { r ->
            r.inputs.keys.none { it in path } && !isUnpacking(id, r)
        }

    private fun isUnpacking(id: String, r: Recipe): Boolean =
        r.inputs.size == 1 && r.output > r.inputs.values.sum() &&
            db[r.inputs.keys.first()]?.recipes?.any { id in it.inputs } == true

    private companion object {
        const val MAX_DEPTH = 12
        const val MAX_NODES = 2000
    }
}
