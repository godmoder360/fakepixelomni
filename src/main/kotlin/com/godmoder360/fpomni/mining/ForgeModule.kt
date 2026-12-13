package com.godmoder360.fpomni.mining

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.Patterns
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.data.Container
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import com.godmoder360.fpomni.inventory.ContainerEvent
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive

object ForgeModule : Module("forge", "Forge Timers", Category.MINING, "Countdown for every forge slot") {
    private const val SECTION = "forge"

    private fun data() = ProfileStore.section(SECTION)

    private fun entries(): List<Pair<Int, JsonObject>> = data().entrySet()
        .mapNotNull { e -> e.key.toIntOrNull()?.let { it to e.value.asJsonObject } }.sortedBy { it.first }

    override fun register() {
        on<ContainerEvent> { if (Patterns["title.forge"].matches(it.container.title)) read(it.container) }
        on<SecondEvent> { alert() }
        HudManager.add(object : HudElement("forge", "Forge timers", 0.8f, 0.05f) {
            private fun lines(editing: Boolean): List<String> {
                val now = System.currentTimeMillis()
                val out = entries().map { (slot, o) ->
                    val left = o.get("end").asLong - now
                    val time = if (left <= 0) "§aReady" else "§f${Text.duration(left / 1000)}"
                    "§7$slot. ${o.get("name").asString}: $time"
                }
                if (out.isEmpty()) return if (editing) listOf("§6Forge", "§71. Refined Mithril: §f2h 10m 0s") else out
                return listOf("§6Forge") + out
            }

            override fun enabled() = this@ForgeModule.enabled.value
            override fun visible() = SkyBlockState.inSkyBlock && data().entrySet().isNotEmpty()
            override fun width(editing: Boolean) = 14 + (lines(editing).maxOfOrNull { Render.width(it) } ?: 0)
            override fun height(editing: Boolean) = 10 * lines(editing).size

            override fun draw(editing: Boolean) {
                Render.icon("clock", 0, 0, 10)
                lines(editing).forEachIndexed { i, s -> Render.text(s, if (i == 0) 14 else 0, i * 10) }
            }
        })
    }

    private fun read(c: Container) {
        // An empty page means the server has not filled it yet.
        if (c.items.isEmpty()) return
        val now = System.currentTimeMillis()
        var changed = false
        for (slot in 1..7) {
            val item = c.at(slot + 9)
            val entry = item?.let { ForgeLogic.slot(it.name, it.lore, now) }
            val key = slot.toString()
            val old = data().get(key)?.asJsonObject
            if (entry == null) {
                if (old != null) {
                    data().remove(key)
                    changed = true
                }
                continue
            }
            // Remaining time is rounded by the server, so small differences are not changes.
            if (old != null && old.get("name").asString == entry.name && Math.abs(old.get("end").asLong - entry.end) < 60_000) continue
            val o = JsonObject()
            o.add("name", JsonPrimitive(entry.name))
            o.add("end", JsonPrimitive(entry.end))
            o.add("alerted", JsonPrimitive(entry.end <= now))
            data().add(key, o)
            changed = true
        }
        if (changed) save()
    }

    private fun alert() {
        if (!SkyBlockState.inSkyBlock) return
        val now = System.currentTimeMillis()
        for ((slot, o) in entries()) {
            if (o.get("alerted")?.asBoolean == true || o.get("end").asLong > now) continue
            o.add("alerted", JsonPrimitive(true))
            Notifications.show("§6Forge slot $slot: §f${o.get("name").asString} §ais ready", 6, "done")
            save()
        }
    }

    private fun save() {
        ProfileStore.markDirty(SECTION)
        ProfileStore.flush()
    }
}
