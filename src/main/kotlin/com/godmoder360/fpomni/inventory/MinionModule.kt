package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.data.Container
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.gui.Panel
import com.google.gson.JsonObject
import net.minecraftforge.client.event.GuiScreenEvent
import java.io.File

object MinionModule : Module("minion_calc", "Minion Calculator", Category.INVENTORY, "Items/hour, coins/day and time until full in minion menus") {
    private var shownFor: Container? = null
    private var lines: List<String> = emptyList()
    private val drops by lazy { loadDrops() }

    override fun register() {
        on<GuiScreenEvent.DrawScreenEvent.Post> {
            val c = ContainerWatcher.current ?: return@on
            if (!GameData.items.ready || !c.title.contains(" Minion ")) return@on
            if (c !== shownFor) {
                shownFor = c
                lines = describe(c)
            }
            Panel.beside(lines)
        }
    }

    /** Bundled averages, with config/fpomni/minion_drops.json on top. */
    private fun loadDrops(): Map<String, Map<String, Double>> {
        val result = HashMap<String, Map<String, Double>>()
        fun merge(o: JsonObject?) = o?.entrySet()?.forEach { (type, v) ->
            if (v.isJsonObject) result[type] = v.asJsonObject.entrySet().associate { it.key to it.value.asDouble }
        }
        merge(GameData.items.json("data/minion_drops.json"))
        merge(JsonStore.read(File(GameData.configDir, "minion_drops.json")))
        return result
    }

    private fun describe(c: Container): List<String> {
        val db = GameData.items
        val generator = db.idByName(c.title) ?: return listOf("§cNo data for ${c.title}")
        val base = MinionMath.actionSeconds(db, generator) ?: return listOf("§cNo speed data")
        val type = MinionMath.typeOf(generator)
        var products = drops[type]?.toMutableMap() ?: return listOf("§eNo drop table for $type")

        var speed = 0.0
        var multiplier = 1.0
        var compactor = false
        var hopper = 0.0
        var blocks = false
        var smelter = false
        var flint = false
        // Speed and output lost when a timed fuel runs out.
        var fuelSpeed = 0.0
        var fuelMultiplier = 1.0
        var fuelHours = 0
        val fitted = ArrayList<String>()
        // Outputs are skipped: coal and enchanted coal are also fuels.
        val smelted = MinionMath.smelt(products).keys
        val made = products.keys + smelted + "FLINT"
        val outputs = made + made.mapNotNull { MinionMath.superForm(db, it)?.first } +
            made.mapNotNull { MinionMath.blockForm(db, it)?.first }
        for (item in c.items.filter { it.id !in outputs }.distinctBy { it.id }) {
            val lore = db[item.id]?.lore ?: continue
            val kind = lore.firstOrNull { it.startsWith("Minion ") } ?: continue
            fitted.add(item.name)
            if (kind == "Minion Fuel" || kind.startsWith("Minion Fuel ") || kind == "Minion Upgrade") {
                var bonus = MinionMath.speed(db, item.id)
                // The Solar Panel only works in daylight.
                if (item.id == "SOLAR_PANEL") bonus /= 2
                val times = MinionMath.multiplier(db, item.id)
                speed += bonus
                multiplier *= times
                MinionMath.fuelHours(db, item.id)?.let {
                    fuelSpeed += bonus
                    fuelMultiplier *= times
                    fuelHours = it * item.count
                }
            }
            if (item.id == "SUPER_COMPACTOR_3000") compactor = true
            if (item.id == "COMPACTOR") blocks = true
            if (item.id == "AUTO_SMELTER") smelter = true
            if (item.id == "FLINT_SHOVEL") flint = true
            if (item.id == "BUDGET_HOPPER") hopper = 0.5
            if (item.id == "ENCHANTED_HOPPER") hopper = 0.7
            // Approximate: one diamond on about 10% of harvests.
            if (item.id == "DIAMOND_SPREADING") products["DIAMOND"] = (products["DIAMOND"] ?: 0.0) + 0.1
        }

        if (smelter) products = MinionMath.smelt(products).toMutableMap()
        if (flint) products = products.mapKeys { if (it.key == "GRAVEL") "FLINT" else it.key }.toMutableMap()
        val compaction = when {
            compactor -> products.keys.mapNotNull { id -> MinionMath.superForm(db, id)?.let { id to it } }.toMap()
            blocks -> products.keys.mapNotNull { id -> MinionMath.blockForm(db, id)?.let { id to it } }.toMap()
            else -> emptyMap()
        }
        val stored = c.items.filter { it.id in products || compaction.values.any { p -> p.first == it.id } }
            .sumOf { it.count }
        val capacity = MinionMath.capacity(db, generator) ?: 0
        val setup = MinionMath.Setup(base, capacity, speed, multiplier, products, compaction)
        val r = MinionMath.calculate(setup, stored) { GameData.prices.value(it) }

        val out = arrayListOf("§b${c.title}", "§7Action: §f${base}s §7Speed: §a+${speed.toInt()}%")
        if (fitted.isNotEmpty()) out.add("§7Fitted: §f${fitted.joinToString()}")
        r.outputs.forEach { out.add("§f${db.name(it.id)}: §a${String.format("%.1f", it.perHour)}/h") }
        out.add("§7Coins/day: §6${Numbers.coins(r.coinsPerDay)}")
        if (fuelHours in 1..23) {
            val bare = MinionMath.Setup(base, capacity, speed - fuelSpeed, multiplier / fuelMultiplier, products, compaction)
            val plain = MinionMath.calculate(bare, stored) { GameData.prices.value(it) }.coinsPerDay
            val day = MinionMath.dayWithExpiry(r.coinsPerDay, plain, fuelHours)
            out.add("§7If not refuelled (${fuelHours}h fuel): §6${Numbers.coins(day)}")
        }
        if (r.unpriced.isNotEmpty()) out.add("§8No price: ${r.unpriced.joinToString { db.name(it) }}")
        if (capacity > 0) {
            out.add("§7Storage: §f$stored/$capacity")
            out.add(r.secondsToFull?.let { if (it == 0L) "§cFull now" else "§7Full in: §e${Text.duration(it)}" } ?: "")
        }
        if (hopper > 0) {
            val perDay = r.outputs.sumOf { (GameData.prices.npc(it.id) ?: 0.0) * it.perHour * 24 * hopper }
            out.add("§7Hopper when full: §6${Numbers.coins(perDay)}/day")
        }
        out.add("§8Estimate from average drops")
        return out
    }
}
