package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.data.ItemDatabase

/** Ranks missing accessories and upgrades by what they cost per point of Magical Power. */
object Accessories {
    class Suggestion(val id: String, val gain: Int, val cost: Double?, val rawItems: Long, val upgradeOf: String?)

    fun suggest(db: ItemDatabase, owned: Set<String>, ignored: Set<String>, price: (String) -> Double?): List<Suggestion> {
        val pool = db.all().filter {
            it.isAccessory && it.accessoryPower != null && it.id !in db.ignoredAccessories
        }.associateBy { it.id }

        // Group upgrade chains so only one step per chain is offered.
        val parent = HashMap<String, String>()
        fun find(x: String): String {
            var r = x
            while (parent[r] != null) r = parent[r]!!
            return r
        }
        for ((low, highs) in db.upgrades) for (high in highs) {
            val a = find(low)
            val b = find(high)
            if (a != b) parent[a] = b
        }

        val tree = CraftingTree(db)
        val result = ArrayList<Suggestion>()
        for (family in pool.values.groupBy { find(it.id) }.values) {
            val members = family.sortedBy { it.accessoryPower }
            val have = members.lastOrNull { it.id in owned }
            val haveAp = have?.accessoryPower ?: 0
            val next = members.firstOrNull { it.accessoryPower!! > haveAp && it.id !in owned && it.id !in ignored } ?: continue

            var cost = price(next.id)
            var raw = 0L
            if (tree.choose(next.id) != null) {
                val plan = tree.plan(next.id, 1, if (have == null) emptyMap() else mapOf(have.id to 1L))
                raw = plan.missing.values.sum()
                if (cost == null) {
                    val parts = plan.missing.map { (id, n) -> price(id)?.times(n) }
                    if (parts.all { it != null }) cost = parts.sumOf { it!! }
                }
            }
            result.add(Suggestion(next.id, next.accessoryPower!! - haveAp, cost, raw, have?.id))
        }
        // Known prices first; unpriced ones by power, craftable before unobtainable-by-craft.
        return result.sortedWith(
            compareBy<Suggestion>(
                { it.cost == null },
                { if (it.cost != null) it.cost / it.gain else 0.0 },
                { if (it.rawItems == 0L) 1 else 0 },
                { -it.gain },
                { it.rawItems }
            )
        )
    }
}
