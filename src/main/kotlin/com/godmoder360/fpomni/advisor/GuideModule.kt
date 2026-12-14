package com.godmoder360.fpomni.advisor

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.inventory.Accessories
import com.godmoder360.fpomni.inventory.ContainerEvent
import com.godmoder360.fpomni.inventory.StorageCache
import com.godmoder360.fpomni.inventory.StorageModule
import com.google.gson.JsonPrimitive

object GuideModule : Module("guide", "Progression Guide", Category.GENERAL, "What to get next: /fpomni guide") {
    private fun data() = ProfileStore.section("guide")

    private fun save() {
        ProfileStore.markDirty("guide")
        ProfileStore.flush()
    }

    private fun show(reply: (String) -> Unit) {
        if (!GameData.items.ready) return reply("Item data is still loading")
        val owned = StorageCache.accessories(StorageModule.data())
        val mp = owned.sumOf { GameData.items[it]?.accessoryPower ?: 0 }
        val data = data()
        val skills = data.entrySet().filter { it.key.startsWith("skill.") }
            .associate { it.key.removePrefix("skill.") to it.value.asInt }
        val ticked = data.entrySet().filter { it.key.startsWith("done.") }
            .mapNotNull { it.key.removePrefix("done.").toIntOrNull() }.toSet()

        reply("§bProgression (about $mp Magical Power)")
        if (owned.isEmpty()) reply("§eOpen every Accessory Bag page so accessories are counted")
        if (skills.isEmpty()) reply("§eOpen your Skills menu so skill levels are counted")
        val next = Progression.STEPS.indices.filter { !Progression.done(it, mp, skills, ticked) }.take(3)
        next.forEach { reply("§f${it + 1}. ${Progression.STEPS[it].text}") }
        if (next.isEmpty()) reply("§aEvery listed step is done")
        if (owned.isNotEmpty()) {
            val ignored = ProfileStore.section("accessories").entrySet().map { it.key }.toSet()
            reply("§bNext accessories, best value first:")
            Accessories.suggest(GameData.items, owned, ignored) { GameData.prices.value(it) }.take(5).forEach {
                val cost = it.cost?.let { c -> Numbers.coins(c) } ?: "price unknown"
                reply("§a+${it.gain} §f${GameData.items.name(it.id)} §7$cost")
            }
        }
        reply("§7Tick a step: /fpomni guide done <number>")
    }

    override fun register() {
        on<ContainerEvent> { e ->
            if (e.container.title != "Your Skills") return@on
            val found = e.container.items.mapNotNull { Progression.skill(it.name) }
            found.forEach { data().add("skill.${it.first}", JsonPrimitive(it.second)) }
            if (found.isNotEmpty()) save()
        }
        Commands.register("guide", "/fpomni guide [done|undo <number>] - what to get next") { args, reply ->
            val number = args.getOrNull(1)?.toIntOrNull()?.minus(1)
            val action = args.getOrNull(0)?.lowercase()
            if (number != null && number in Progression.STEPS.indices && (action == "done" || action == "undo")) {
                if (action == "done") data().add("done.$number", JsonPrimitive(true)) else data().remove("done.$number")
                save()
            }
            show(reply)
        }
    }
}
