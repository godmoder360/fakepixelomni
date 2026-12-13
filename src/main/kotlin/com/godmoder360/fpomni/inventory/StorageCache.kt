package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.data.Container
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.data.SlotItem
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive

/** What was last seen in each storage, as {source: {itemId: count}}. */
object StorageCache {
    private val ENDER = Regex("^Ender Chest (?:✦ )?\\((\\d+)/\\d+\\)")
    private val BACKPACK = Regex("Backpack (?:✦ )?\\(Slot #(\\d+)\\)")
    // Fakepixel titles, taken from the formats Aetheria reads.
    private val ENDER_PAGE = Regex("^Ender Chest \\(Page (\\d+)\\)")
    private val BACKPACK_FP = Regex("^.+ Backpack (\\d+)/(\\d+)")
    private val ACCESSORY = Regex("^Accessory Bag(?: \\((\\d+)/\\d+\\))?$")
    private val STORED = Regex("Stored: ([0-9,.]+[kKmM]?)/")
    const val ACCESSORY_PREFIX = "accessory-"
    const val INVENTORY = "inventory"

    /** Storage key for a GUI title, or null if it is not a storage screen. */
    fun sourceOf(title: String): String? {
        ENDER.find(title)?.let { return "ender-${it.groupValues[1]}" }
        BACKPACK.find(title)?.let { return "backpack-${it.groupValues[1]}" }
        ENDER_PAGE.find(title)?.let { return "ender-${it.groupValues[1]}" }
        BACKPACK_FP.find(title)?.let { return "backpack-${it.groupValues[1]}" }
        ACCESSORY.find(title)?.let { return ACCESSORY_PREFIX + it.groupValues[1].ifEmpty { "1" } }
        if (title.endsWith(" Sack") || title.endsWith("Sack of Sacks")) return "sack-$title"
        return null
    }

    fun record(data: JsonObject, source: String, items: List<SlotItem>): Boolean {
        val counts = LinkedHashMap<String, Long>()
        for (item in items) {
            if (item.id.isEmpty()) continue
            val amount = if (source.startsWith("sack-")) {
                // Sack icons show the stored amount in their lore, not as a stack size.
                item.lore.firstNotNullOfOrNull { STORED.find(it) }?.let { Numbers.parse(it.groupValues[1])?.toLong() } ?: continue
            } else item.count.toLong()
            counts[item.id] = (counts[item.id] ?: 0L) + amount
        }
        val o = JsonObject()
        counts.forEach { (id, n) -> o.add(id, JsonPrimitive(n)) }
        if (data.get(source) == o) return false
        data.add(source, o)
        return true
    }

    /** Owned amounts across everything. Accessory bag items are in use, so they are left out. */
    fun totals(data: JsonObject): Map<String, Long> {
        val total = HashMap<String, Long>()
        for ((source, value) in data.entrySet()) {
            if (source.startsWith(ACCESSORY_PREFIX) || !value.isJsonObject) continue
            for ((id, n) in value.asJsonObject.entrySet()) total[id] = (total[id] ?: 0L) + n.asLong
        }
        return total
    }

    fun accessories(data: JsonObject): Set<String> =
        data.entrySet().filter { it.key.startsWith(ACCESSORY_PREFIX) && it.value.isJsonObject }
            .flatMap { e -> e.value.asJsonObject.entrySet().map { it.key } }.toSet()

    fun isStorage(c: Container) = sourceOf(c.title) != null
}
