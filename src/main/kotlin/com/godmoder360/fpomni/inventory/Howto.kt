package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.data.ItemDatabase
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.data.SourceIndex
import com.godmoder360.fpomni.core.Text
import com.google.gson.JsonObject

/** Turns what is known about an item into short lines: where to get it when it cannot be crafted. */
object Howto {
    private val ISLANDS = mapOf(
        "hub" to "Hub", "combat_1" to "Spider's Den", "combat_2" to "Blazing Fortress", "combat_3" to "The End",
        "mining_1" to "Gold Mine", "mining_2" to "Deep Caverns", "mining_3" to "Dwarven Mines",
        "farming_1" to "The Barn", "foraging_1" to "The Park", "dynamic" to "Private Island",
        "winter" to "Jerry's Workshop", "dungeon_hub" to "Dungeon Hub", "crimson_isle" to "Crimson Isle",
        "crystal_hollows" to "Crystal Hollows", "rift" to "The Rift", "garden" to "The Garden"
    )

    fun island(key: String) = ISLANDS[key] ?: key.replace('_', ' ').replaceFirstChar { it.uppercase() }

    /** An item's definition; pets only exist as tiers ("X;0".."X;4"), so those are tried too. */
    fun def(db: ItemDatabase, id: String) = db[id] ?: (0..5).firstNotNullOfOrNull { db["$id;$it"] }

    private fun amount(db: ItemDatabase, entry: Pair<String, Double>): String {
        val (id, n) = entry
        if (id == "SKYBLOCK_COIN") return "${Numbers.coins(n)} coins"
        val count = if (n == Math.floor(n)) n.toLong().toString() else n.toString()
        return "${count}x ${(def(db, id)?.name ?: id).removePrefix("[Lvl {LVL}] ")}"
    }

    private fun where(s: SourceIndex.Source): String {
        val parts = ArrayList<String>()
        if (s.island.isNotEmpty()) parts.add(island(s.island))
        if (s.x != null) parts.add("${s.x}, ${s.y}, ${s.z}")
        return if (parts.isEmpty()) "" else " (${parts.joinToString(" ")})"
    }

    private fun describe(db: ItemDatabase, s: SourceIndex.Source): String {
        val cost = s.cost.joinToString(", ") { amount(db, it) }
        return when (s.kind) {
            SourceIndex.Kind.SHOP -> "Buy from ${s.who}${where(s)} for $cost"
            SourceIndex.Kind.TRADE -> "Trade with ${s.who}${where(s)}: $cost"
            SourceIndex.Kind.DROP -> "Dropped by ${s.who}" + (if (s.level > 0) " (Lv ${s.level})" else "") + (if (s.chance.isNotEmpty()) ", ${s.chance}" else "")
            SourceIndex.Kind.KAT -> "Kat upgrade: $cost" + (if (s.seconds > 0) ", ${Text.duration(s.seconds)}" else "")
            SourceIndex.Kind.FORGE -> "Forge: $cost" + (if (s.seconds > 0) ", ${Text.duration(s.seconds)}" else "")
        }
    }

    /**
     * [notes] holds your own entries (id or lowercase name -> text); they come first.
     * Returns an empty list when nothing is known.
     */
    fun lines(db: ItemDatabase, notes: JsonObject, id: String): List<String> {
        val base = id.substringBefore(';')
        val item = def(db, id) ?: def(db, base) ?: return emptyList()
        val out = ArrayList<String>()
        (notes.get(base.lowercase()) ?: notes.get(item.name.removePrefix("[Lvl {LVL}] ").lowercase()))?.let { e ->
            if (e.isJsonPrimitive) out.add("§e${e.asString}")
            if (e.isJsonArray) e.asJsonArray.forEach { out.add("§e${it.asString}") }
        }
        if (item.recipes.isNotEmpty()) out.add("§aCraftable: Ctrl+R or /fpomni craft")
        val found = db.sources.of(base)
        // Drops can be long; show the first few and count the rest.
        val drops = found.filter { it.kind == SourceIndex.Kind.DROP }
        found.filter { it.kind != SourceIndex.Kind.DROP }.forEach { out.add(describe(db, it)) }
        drops.take(3).forEach { out.add(describe(db, it)) }
        if (drops.size > 3) out.add("§7and ${drops.size - 3} more mobs")
        if (found.none { it.kind == SourceIndex.Kind.SHOP || it.kind == SourceIndex.Kind.TRADE }) {
            // An NPC named after the item, such as the Grandma Wolf NPC.
            db.sources.place("${base}_NPC")?.let { (name, island, pos) ->
                val spot = listOfNotNull(island.takeIf { it.isNotEmpty() }?.let { island(it) }, pos?.let { "${it.first}, ${it.second}, ${it.third}" })
                out.add("NPC $name" + if (spot.isEmpty()) "" else " (${spot.joinToString(" ")})")
            }
        }
        // A tier id shows its own Kat price; a plain name only says that Kat is one way to get it.
        val tier = db.sources.upgrade(id)
        if (tier.isNotEmpty()) tier.forEach { out.add(describe(db, it)) }
        else if (id == base && db.sources.hasUpgrade(base)) out.add("Upgrade from a lower rarity with Kat")
        db.sources.hint(base)?.let { out.add("§7$it") }
        return out
    }

    /** Text from the search bar to an item id: exact name first, then the shortest name containing it. */
    fun match(db: ItemDatabase, text: String): String? {
        val t = text.trim()
        if (t.length < 3) return null
        db.idByName(t)?.let { return it.substringBefore(';') }
        val lower = t.lowercase()
        return db.all().asSequence()
            .filter { it.name.lowercase().removePrefix("[lvl {lvl}] ").contains(lower) }
            .minByOrNull { it.name.length }?.id?.substringBefore(';')
    }
}
