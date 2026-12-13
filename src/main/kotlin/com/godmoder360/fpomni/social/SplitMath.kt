package com.godmoder360.fpomni.social

import com.godmoder360.fpomni.data.Container
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.data.SlotItem

object SplitMath {
    private val REFUSAL = Regex("(?i)^(you don't have enough|you do not have enough|you cannot afford|you don't have that many coins|you don't have the space|your inventory is full|you can't claim|you have already)")

    /** A server line saying a reward chest was not bought. */
    fun isRefusal(line: String) = REFUSAL.containsMatchIn(line)

    /** Whole-coin shares that always add back up to [total]. */
    fun shares(total: Long, people: Int): List<Long> {
        val n = people.coerceIn(1, 5)
        val base = total / n
        val extra = (total % n).toInt()
        return List(n) { base + if (it < extra) 1 else 0 }
    }

    class Side(val coins: Double, val unpriced: List<String>)

    private val COIN_ITEM = Regex("^([0-9][0-9,.]*[kKmMbB]?) coins$")

    fun value(items: List<SlotItem>, price: (String) -> Double?): Side {
        var total = 0.0
        val unknown = ArrayList<String>()
        for (item in items) {
            val coins = COIN_ITEM.find(item.name)?.let { Numbers.parse(it.groupValues[1]) }
            if (coins != null) {
                total += coins
                continue
            }
            val p = price(item.id)
            if (p == null) unknown.add(item.name) else total += p * item.count
        }
        return Side(total, unknown)
    }

    /** The trade window is 9x5: your 4x4 block on the left, theirs on the right. */
    fun isTrade(c: Container) = c.title.startsWith("You    ") && c.size == 45
    fun tradeSide(c: Container, mine: Boolean) = c.items.filter {
        it.slot / 9 < 4 && (if (mine) it.slot % 9 < 4 else it.slot % 9 > 4) && it.name.isNotBlank()
    }

    private val REWARD = Regex("^(Wood|Gold|Diamond|Emerald|Obsidian|Bedrock)( Chest)?$")
    fun isRewardChest(c: Container) = REWARD.matches(c.title) && c.items.any { it.name == "Open Reward Chest" }
    fun rewards(c: Container) = c.items.filter { it.slot in 9..17 && it.id.isNotEmpty() }

    fun rewardCost(c: Container): Double {
        val button = c.items.firstOrNull { it.name == "Open Reward Chest" } ?: return 0.0
        val line = button.lore.firstOrNull { it.trim().endsWith("Coins") } ?: return 0.0
        return Numbers.parse(line) ?: 0.0
    }
}
