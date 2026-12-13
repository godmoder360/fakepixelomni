package com.godmoder360.fpomni.data

/** One slot of a GUI or inventory, with formatting already stripped. */
data class SlotItem(val slot: Int, val id: String, val name: String, val count: Int, val lore: List<String>)

/** Contents of an open chest-style GUI. [items] holds only the chest's own slots. */
data class Container(val title: String, val size: Int, val items: List<SlotItem>) {
    fun at(slot: Int): SlotItem? = items.firstOrNull { it.slot == slot }
}

data class Recipe(val output: Int, val inputs: Map<String, Int>)

class ItemDef(
    val id: String,
    val name: String,
    val lore: List<String>,
    val recipes: List<Recipe>
) {
    val accessoryPower: Int? get() = Numbers.accessoryPower(lore)
    val isAccessory: Boolean get() = lore.lastOrNull { it.isNotBlank() }?.contains("ACCESSORY") == true
}
