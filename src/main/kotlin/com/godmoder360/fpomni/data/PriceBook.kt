package com.godmoder360.fpomni.data

import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive

/**
 * Coin values. There is no price API for Fakepixel, so prices are learned from the Bazaar
 * and Auction House screens you open, or set by hand. Priority: manual, Bazaar, AH, NPC.
 * [data] is edited in place; [dirty] tells the owner to save it.
 */
class PriceBook(var data: JsonObject = JsonObject(), private val npc: Map<String, Double> = emptyMap()) {
    var dirty = false

    private fun table(kind: String): JsonObject {
        data.get(kind)?.takeIf { it.isJsonObject }?.let { return it.asJsonObject }
        return JsonObject().also { data.add(kind, it) }
    }

    private fun read(kind: String, id: String): Double? = table(kind).get(id)?.asDouble

    fun set(kind: String, id: String, value: Double?) {
        if (value == null) table(kind).remove(id)
        else if (read(kind, id) != value) table(kind).add(id, JsonPrimitive(value))
        else return
        dirty = true
    }

    fun setManual(id: String, value: Double?) = set(MANUAL, id, value)
    fun npc(id: String): Double? = npc[id]
    fun value(id: String): Double? = read(MANUAL, id) ?: read(BAZAAR, id) ?: read(AUCTION, id) ?: npc[id]

    /** Picks up prices from whatever market screen is open. */
    fun learn(c: Container) {
        val market = c.title.contains("Bazaar") || c.title.contains("➜")
        val auction = c.title.startsWith("Auctions") || c.title.contains("Auction House") || c.title.contains("Auctions Browser")
        if (market) {
            for (item in c.items) {
                // Category pages list the products themselves.
                line(item, "Sell price:")?.let { set(BAZAAR, item.id, it) }
                // Product pages: a "Sell Instantly" button describes the item shown in slot 13.
                if (item.name == "Sell Instantly") {
                    val product = c.at(13)?.id
                    val price = line(item, "Price per unit:")
                    if (!product.isNullOrEmpty() && price != null) set(BAZAAR, product, price)
                }
            }
        }
        if (auction) {
            // Cheapest unit price per item on this page.
            c.items.mapNotNull { i -> line(i, "Buy it now:")?.let { i.id to it / i.count.coerceAtLeast(1) } }
                .filter { it.first.isNotEmpty() }
                .groupBy({ it.first }, { it.second })
                .forEach { (id, prices) -> set(AUCTION, id, prices.minOrNull()) }
        }
    }

    private fun line(item: SlotItem, prefix: String): Double? =
        item.lore.firstOrNull { it.trim().startsWith(prefix) }?.substringAfter(prefix)?.let { Numbers.parse(it) }
            ?.takeIf { item.id.isNotEmpty() || item.name == "Sell Instantly" }

    companion object {
        const val MANUAL = "manual"
        const val BAZAAR = "bazaar"
        const val AUCTION = "auction"
    }
}
