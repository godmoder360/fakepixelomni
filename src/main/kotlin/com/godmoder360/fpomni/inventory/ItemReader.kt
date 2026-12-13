package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.data.SlotItem
import com.google.gson.JsonParser
import net.minecraft.item.ItemStack

/** Turns a Minecraft stack into the plain data the rest of the mod works with. */
object ItemReader {
    fun id(stack: ItemStack): String {
        val extra = stack.tagCompound?.getCompoundTag("ExtraAttributes")
        val id = extra?.getString("id") ?: ""
        if (id == "PET") {
            // Pets are stored as TYPE;tier in the item data.
            return try {
                val info = JsonParser().parse(extra!!.getString("petInfo")).asJsonObject
                "${info.get("type").asString};${TIERS.indexOf(info.get("tier").asString)}"
            } catch (e: RuntimeException) {
                id
            }
        }
        if (id.isNotEmpty()) return id.replace(':', '-')
        // Vanilla items and menu icons carry no id; match by name.
        return GameData.items.idByName(Text.strip(stack.displayName)) ?: ""
    }

    fun lore(stack: ItemStack): List<String> {
        val list = stack.tagCompound?.getCompoundTag("display")?.getTagList("Lore", 8) ?: return emptyList()
        return (0 until list.tagCount()).map { Text.strip(list.getStringTagAt(it)) }
    }

    fun read(slot: Int, stack: ItemStack) =
        SlotItem(slot, id(stack), Text.strip(stack.displayName), stack.stackSize, lore(stack))

    private val TIERS = listOf("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC")
}
