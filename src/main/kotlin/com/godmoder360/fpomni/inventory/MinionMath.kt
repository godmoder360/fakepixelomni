package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.data.ItemDatabase
import com.godmoder360.fpomni.data.Numbers

/**
 * Minion output estimate. An action cycle is place + harvest, so one harvest takes two
 * "Time Between Actions". Drop amounts are approximate averages (assets/fpomni/data).
 */
object MinionMath {
    class Setup(
        val baseSeconds: Double,
        val capacity: Int,
        val speedPercent: Double,
        val dropMultiplier: Double,
        /** product id -> average items per harvest */
        val drops: Map<String, Double>,
        /** product id -> (enchanted id, raw items per enchanted item), when compacted */
        val compaction: Map<String, Pair<String, Int>> = emptyMap()
    )

    class Output(val id: String, val perHour: Double)

    class Result(val outputs: List<Output>, val coinsPerDay: Double, val unpriced: List<String>, val secondsToFull: Long?)

    fun calculate(s: Setup, stored: Int, price: (String) -> Double?): Result {
        val harvests = 3600.0 / (2.0 * s.baseSeconds / (1.0 + s.speedPercent / 100.0))
        val outputs = s.drops.map { (id, amount) ->
            val raw = harvests * amount * s.dropMultiplier
            val compact = s.compaction[id]
            if (compact == null) Output(id, raw) else Output(compact.first, raw / compact.second)
        }
        var coins = 0.0
        val unpriced = ArrayList<String>()
        for (o in outputs) {
            val p = price(o.id)
            if (p == null) unpriced.add(o.id) else coins += o.perHour * 24 * p
        }
        val rate = outputs.sumOf { it.perHour }
        val full = if (s.capacity <= 0 || rate <= 0) null
        else Math.round((s.capacity - stored).coerceAtLeast(0) / rate * 3600)
        return Result(outputs, coins, unpriced, full)
    }

    private val SMELT = mapOf(
        "COBBLESTONE" to "STONE", "SAND" to "GLASS", "IRON_ORE" to "IRON_INGOT", "GOLD_ORE" to "GOLD_INGOT",
        "PORK" to "GRILLED_PORK", "MUTTON" to "COOKED_MUTTON", "RAW_CHICKEN" to "COOKED_CHICKEN",
        "RAW_BEEF" to "COOKED_BEEF", "POTATO_ITEM" to "BAKED_POTATO", "CACTUS" to "INK_SACK-2",
        "NETHERRACK" to "NETHER_BRICK_ITEM", "CLAY_BALL" to "CLAY_BRICK", "LOG" to "COAL-1"
    )

    /** What an Auto Smelter turns drops into. */
    fun smelt(drops: Map<String, Double>): Map<String, Double> {
        val out = LinkedHashMap<String, Double>()
        for ((id, amount) in drops) {
            val to = SMELT[id] ?: id
            out[to] = (out[to] ?: 0.0) + amount
        }
        return out
    }

    /** The block a Compactor makes from [id], and how many it takes. */
    fun blockForm(db: ItemDatabase, id: String): Pair<String, Int>? {
        val base = id.substringBefore('-').removeSuffix("_INGOT").removeSuffix("_ITEM").removeSuffix("_BALL")
        for (target in listOf("${base}_BLOCK", "${id}_BLOCK")) {
            val amount = db[target]?.recipes?.firstNotNullOfOrNull { r -> r.inputs[id] } ?: continue
            return target to amount
        }
        return null
    }

    /** A Super Compactor's result, going through the block form when that is the only route. */
    fun superForm(db: ItemDatabase, id: String): Pair<String, Int>? {
        enchantedForm(db, id)?.let { return it }
        val block = blockForm(db, id) ?: return null
        val enchanted = enchantedForm(db, block.first) ?: return null
        return enchanted.first to block.second * enchanted.second
    }

    private val HOURS = Regex("for ([0-9]+) hours?")

    /** Hours one of this fuel lasts, or null if it never runs out. */
    fun fuelHours(db: ItemDatabase, id: String): Int? = HOURS.find(loreText(db, id))?.groupValues?.get(1)?.toIntOrNull()

    /** A day's value when timed fuel runs out after [hours] and is not replaced. */
    fun dayWithExpiry(fuelled: Double, unfuelled: Double, hours: Int): Double {
        val h = hours.coerceIn(0, 24)
        return (fuelled * h + unfuelled * (24 - h)) / 24
    }

    private val ACTION = Regex("Time Between Actions: ([0-9.]+)s")
    private val STORAGE = Regex("Max Storage: ([0-9,]+)")
    private val SPEED = Regex("speed of your minion by ([0-9]+)%")
    private val MULTIPLY = Regex("resources created by ([0-9]+)x")

    private fun loreText(db: ItemDatabase, id: String) = db[id]?.lore?.joinToString(" ") ?: ""

    fun actionSeconds(db: ItemDatabase, id: String) = ACTION.find(loreText(db, id))?.groupValues?.get(1)?.toDoubleOrNull()
    fun capacity(db: ItemDatabase, id: String) = STORAGE.find(loreText(db, id))?.groupValues?.get(1)?.let { Numbers.parse(it)?.toInt() }

    /** Speed bonus of a fuel or upgrade, read from its item description. */
    fun speed(db: ItemDatabase, id: String) = SPEED.find(loreText(db, id))?.groupValues?.get(1)?.toDouble() ?: 0.0
    fun multiplier(db: ItemDatabase, id: String) = MULTIPLY.find(loreText(db, id))?.groupValues?.get(1)?.toDouble() ?: 1.0

    /** "COBBLESTONE_GENERATOR_11" -> "COBBLESTONE" */
    fun typeOf(generatorId: String) = generatorId.substringBeforeLast("_GENERATOR_")

    /** Enchanted items whose id does not follow from the raw item's id. */
    private val ENCHANTED_NAMES = mapOf(
        "LOG" to "ENCHANTED_OAK_LOG", "LOG-1" to "ENCHANTED_SPRUCE_LOG", "LOG-2" to "ENCHANTED_BIRCH_LOG",
        "LOG-3" to "ENCHANTED_JUNGLE_LOG", "LOG_2" to "ENCHANTED_ACACIA_LOG", "LOG_2-1" to "ENCHANTED_DARK_OAK_LOG",
        "BLAZE_ROD" to "ENCHANTED_BLAZE_POWDER", "CACTUS" to "ENCHANTED_CACTUS_GREEN", "INK_SACK-3" to "ENCHANTED_COCOA",
        "INK_SACK-4" to "ENCHANTED_LAPIS_LAZULI", "SULPHUR" to "ENCHANTED_GUNPOWDER", "ENDER_STONE" to "ENCHANTED_ENDSTONE",
        "SUGAR_CANE" to "ENCHANTED_SUGAR", "MYCEL" to "ENCHANTED_MYCELIUM", "MITHRIL_ORE" to "ENCHANTED_MITHRIL"
    )

    /** The enchanted form of [id] and how many raw items make one. */
    fun enchantedForm(db: ItemDatabase, id: String, override: String? = null): Pair<String, Int>? {
        val target = override ?: ENCHANTED_NAMES[id] ?: "ENCHANTED_${id.substringBefore('-').removeSuffix("_INGOT").removeSuffix("_ITEM")}"
        val amount = db[target]?.recipes?.firstNotNullOfOrNull { r -> r.inputs[id] } ?: return null
        return target to amount
    }
}
