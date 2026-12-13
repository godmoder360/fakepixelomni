package com.godmoder360.fpomni.mining

import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Patterns
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.inventory.ContainerWatcher
import net.minecraftforge.event.entity.player.ItemTooltipEvent

object HotmModule : Module("hotm", "Powder to Max", Category.MINING, "Powder left to max each HotM perk") {
    private val perks by lazy {
        GameData.items.json("neu/constants/hotmlayout.json")?.let { HotmMath.perks(it) } ?: emptyMap()
    }

    override fun register() {
        on<ItemTooltipEvent> { e ->
            if (ContainerWatcher.current?.title?.let { Patterns["title.hotm"].matches(it) } != true) return@on
            val stack = e.itemStack ?: return@on
            val perk = perks[Text.strip(stack.displayName).trim().lowercase()] ?: return@on
            val level = e.toolTip.firstNotNullOfOrNull { HotmMath.level(it) } ?: return@on
            val left = perk.toMax(level) ?: return@on
            e.toolTip.add("")
            if (left.isEmpty() || left.values.all { it == 0L }) e.toolTip.add("§aMaxed")
            else left.forEach { (type, amount) -> e.toolTip.add(String.format("§7Powder to max: §b%,d %s", amount, type)) }
        }
    }
}
