package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Scheduler
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.gui.ListScreen
import com.godmoder360.fpomni.gui.Panel
import com.google.gson.JsonPrimitive
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraftforge.client.event.GuiScreenEvent
import org.lwjgl.input.Keyboard

object AccessoryModule : Module("accessories", "Accessory Upgrade Path", Category.INVENTORY, "Missing talismans ranked by cost per Magical Power") {
    override fun register() {
        on<GuiScreenEvent.DrawScreenEvent.Post> {
            val c = ContainerWatcher.current ?: return@on
            if (!c.title.startsWith("Accessory Bag")) return@on
            Panel.beside(listOf("§bAccessory path", "§7/fpomni acc", "§7Open every page once"))
        }
        Commands.register("acc", "/fpomni acc - accessory upgrade path") { _, reply ->
            when {
                !GameData.items.ready -> reply("Item data is still loading")
                StorageCache.accessories(StorageModule.data()).isEmpty() -> reply("Open each Accessory Bag page first")
                else -> Scheduler.later { Minecraft.getMinecraft().displayGuiScreen(PathScreen(null)) }
            }
        }
    }

    private fun ignored(): Set<String> =
        ProfileStore.section("accessories").entrySet().map { it.key }.toSet()

    private class PathScreen(parent: GuiScreen?) : ListScreen(parent) {
        private var list: List<Accessories.Suggestion> = compute()
        private var hide = false

        private fun compute() = Accessories.suggest(
            GameData.items, StorageCache.accessories(StorageModule.data()), ignored()
        ) { GameData.prices.value(it) }

        override fun heading() = "Accessories: ${list.size} possible, +${list.sumOf { it.gain }} MP"
        override fun hint() = if (hide) "§cClick a row to hide it | H: cancel" else "Click: recipe | H: hide mode | U: unhide all"

        override fun key(keyCode: Int, typed: Char) {
            if (keyCode == Keyboard.KEY_H) hide = !hide
            if (keyCode == Keyboard.KEY_U) {
                val data = ProfileStore.section("accessories")
                ignored().forEach { data.remove(it) }
                save()
            }
        }

        private fun save() {
            ProfileStore.markDirty("accessories")
            ProfileStore.flush()
            list = compute()
        }

        override fun rows() = list.map { s ->
            val cost = s.cost?.let { "§6${Numbers.coins(it)}" }
                ?: if (s.rawItems > 0) "§7${s.rawItems} materials" else "§8price unknown"
            val from = s.upgradeOf?.let { " §8(upgrade)" } ?: ""
            Row("§a+${s.gain} §f${GameData.items.name(s.id)} §7- $cost$from") {
                if (hide) {
                    ProfileStore.section("accessories").add(s.id, JsonPrimitive(true))
                    save()
                } else if (CraftingTree(GameData.items).choose(s.id) != null) {
                    mc.thePlayer?.sendChatMessage("/viewrecipe ${s.id}")
                }
            }
        }
    }
}
