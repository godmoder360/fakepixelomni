package com.godmoder360.fpomni.advisor

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Scheduler
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.gui.ListScreen
import com.godmoder360.fpomni.inventory.Accessories
import com.godmoder360.fpomni.inventory.ContainerEvent
import com.godmoder360.fpomni.inventory.CraftingTree
import com.godmoder360.fpomni.inventory.ItemReader
import com.godmoder360.fpomni.inventory.StorageCache
import com.godmoder360.fpomni.inventory.StorageModule
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen

object GuideModule : Module("guide", "Progression Guide", Category.GENERAL, "What to get next, from your gear, skills and coins") {
    private val guide by lazy { Guide(GameData.items.json("data/guide.json") ?: JsonObject()) }

    private fun skills(): Map<String, Int> =
        ProfileStore.section("skills").entrySet().associate { it.key to it.value.asInt }

    private fun remember(found: Pair<String, Int>) {
        val data = ProfileStore.section("skills")
        if (data.get(found.first)?.asInt == found.second) return
        data.add(found.first, JsonPrimitive(found.second))
        ProfileStore.markDirty("skills")
        ProfileStore.flush()
    }

    private fun accessories() = StorageCache.accessories(StorageModule.data())

    private fun owned(): Set<String> {
        val worn = Minecraft.getMinecraft().thePlayer?.inventory?.armorInventory
            ?.mapNotNull { s -> s?.let { ItemReader.id(it) } } ?: emptyList()
        return StorageCache.totals(StorageModule.data()).keys + accessories() + worn
    }

    override fun register() {
        on<ContainerEvent> { e ->
            val title = e.container.title
            if (SkyBlockState.inSkyBlock && (title.contains("Skills") || title.contains("Catacombs") || title.contains("Dungeon"))) {
                e.container.items.forEach { item -> Guide.skill(item.name)?.let { remember(it) } }
            }
        }
        on<ChatLineEvent> { e ->
            val line = e.plain.trim()
            // Only the game's own level-up lines, so chat from players cannot set your level.
            if (!e.actionBar && (line.startsWith("SKILL LEVEL UP") || line.startsWith("DUNGEON LEVEL UP"))) {
                Guide.skill(line)?.let { remember(it) }
            }
        }
        Commands.register("guide", "/fpomni guide - what to do next") { _, reply ->
            if (!GameData.items.ready) reply("Item data is still loading")
            else Scheduler.later { Minecraft.getMinecraft().displayGuiScreen(GuideScreen(null)) }
        }
    }

    private class GuideScreen(parent: GuiScreen?) : ListScreen(parent) {
        override fun heading() = "What to do next"
        override fun hint() = "Click a step: recipe | Scroll | Esc"

        private fun cost(id: String, coins: Double?): String {
            val price = GameData.prices.value(id) ?: return ""
            val color = if (coins != null && coins >= price) "§a" else "§6"
            return " $color(${Numbers.coins(price)})"
        }

        private fun recipe(id: String?): (() -> Unit)? =
            if (id != null && CraftingTree(GameData.items).choose(id) != null) {
                { mc.thePlayer?.sendChatMessage("/viewrecipe $id"); Unit }
            } else null

        override fun rows(): List<Row> {
            val coins = SkyBlockState.purse()
            val have = owned()
            val out = ArrayList<Row>()
            val levels = skills()
            if (levels.isEmpty()) out.add(Row("§eOpen Your Skills once so levels are known"))
            if (have.isEmpty()) out.add(Row("§eOpen your storage and Accessory Bag once"))
            out.add(Row("§7Purse: ${coins?.let { Numbers.coins(it) } ?: "unknown"}. General advice; Fakepixel may differ."))
            for (advice in guide.advise(have, levels)) {
                val level = advice.level?.let { " §7$it" } ?: ""
                out.add(Row("§b${advice.area}$level"))
                val step = advice.step
                if (step == null) out.add(Row("§aAll listed steps done", 1))
                else {
                    val lock = if (advice.locked) "§8[needs ${step.min}] " else ""
                    val price = step.buy?.let { cost(it, coins) } ?: ""
                    out.add(Row("$lock§f${step.text}$price", 1, recipe(step.buy)))
                }
            }
            out.add(Row("§bNext accessories"))
            val next = if (accessories().isEmpty()) emptyList() else Accessories.suggest(
                GameData.items, accessories(), ProfileStore.section("accessories").entrySet().map { it.key }.toSet()
            ) { GameData.prices.value(it) }.take(5)
            if (next.isEmpty()) out.add(Row("§7Open every Accessory Bag page first", 1))
            next.forEach { s ->
                val price = s.cost?.let { cost(s.id, coins) } ?: ""
                out.add(Row("§a+${s.gain} MP §f${GameData.items.name(s.id)}$price", 1, recipe(s.id)))
            }
            return out
        }
    }
}
