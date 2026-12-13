package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.data.GameData
import net.minecraft.client.Minecraft

/** Remembers storage contents and learns market prices; other features read both. */
object StorageModule : Module("storage_cache", "Storage & Price Memory", Category.INVENTORY, "Remembers sacks, chests, backpacks and prices you view") {
    override fun register() {
        on<ContainerEvent> { e ->
            if (!SkyBlockState.inSkyBlock) return@on
            GameData.prices.learn(e.container)
            val source = StorageCache.sourceOf(e.container.title) ?: return@on
            // An empty read usually means the items have not arrived yet.
            if (e.container.items.isEmpty()) return@on
            save(source, e.container.items)
        }
        on<SecondEvent> {
            if (!SkyBlockState.inSkyBlock) return@on
            val inventory = Minecraft.getMinecraft().thePlayer?.inventory?.mainInventory ?: return@on
            save(StorageCache.INVENTORY, inventory.mapIndexedNotNull { i, s -> s?.let { ItemReader.read(i, it) } })
        }
    }

    private fun save(source: String, items: List<com.godmoder360.fpomni.data.SlotItem>) {
        if (StorageCache.record(data(), source, items)) {
            ProfileStore.markDirty("storage")
            ProfileStore.flush()
        }
    }

    fun data() = ProfileStore.section("storage")
}
