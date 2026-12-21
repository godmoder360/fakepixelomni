package com.godmoder360.fpomni.slayers

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Patterns
import com.godmoder360.fpomni.core.Resets
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.data.Container
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import com.godmoder360.fpomni.inventory.ContainerEvent
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraftforge.fml.common.gameevent.TickEvent

object SlayerModule : Module("slayer", "Slayer ETA", Category.SLAYERS, "Mobs left to spawn, cycle times, drops and RNG meter") {
    private val DROP get() = Patterns["slayer.drop"]
    private val RNG get() = Patterns["slayer.rng"]
    private val METER = Regex("([\\d,.]+[kKmM]?)/([\\d,.]+[kKmM]?)")
    private val tracker = SlayerTracker()
    private val drops = LinkedHashMap<String, Int>()
    private var lastBoss = ""
    private var lastSeen = 0L
    private var ticks = 0

    private fun meters() = ProfileStore.section("rngmeter")

    override fun register() {
        Resets.register("slayer") {
            tracker.reset()
            drops.clear()
        }
        on<TickEvent.ClientTickEvent> {
            if (++ticks < 4 || !SkyBlockState.inSkyBlock) return@on
            ticks = 0
            val now = System.currentTimeMillis()
            tracker.update(SkyBlockState.readSidebar(), now)
            tracker.quest?.let {
                lastBoss = it.boss
                lastSeen = now
            }
        }
        on<ChatLineEvent> { e ->
            if (e.actionBar) return@on
            val line = e.plain.trim()
            val now = System.currentTimeMillis()
            if (line == "SLAYER QUEST COMPLETE!") {
                val tier = tracker.quest?.tier ?: 0
                tracker.completed(now)
                addMeterXp(lastBoss, SlayerTracker.slayerXp(tier))
            }
            // Fakepixel prints the meter in chat; that beats our own running estimate.
            RNG.find(line)?.let { m -> m.groupValues[1].toDoubleOrNull()?.let { setMeter(lastBoss, it, 100.0) } }
            // Only drops seen around a slayer quest belong to the slayer.
            if (now - lastSeen < 10_000) DROP.find(line)?.let {
                val name = it.groupValues[1]
                drops[name] = (drops[name] ?: 0) + 1
            }
        }
        on<ContainerEvent> { readMeter(it.container) }
        Commands.register("slayer", "/fpomni slayer - session kills, drops and RNG meters") { _, reply ->
            reply("Boss kills this session: ${tracker.bossKills}")
            drops.forEach { (name, n) ->
                val rate = if (tracker.bossKills == 0) "" else String.format(" (%.1f%% of bosses)", 100.0 * n / tracker.bossKills)
                reply("$name x$n$rate")
            }
            meters().entrySet().forEach { reply("${it.key} RNG meter: ${meterText(it.key)}") }
        }

        HudManager.add(object : HudElement("slayer", "Slayer ETA", 0.01f, 0.12f) {
            private fun lines(editing: Boolean): List<String> {
                val q = tracker.quest
                if (q == null) return if (editing) listOf("§5Slayer", "§7Mobs left: §f42", "§7Avg cycle: §f1m 20s") else emptyList()
                val out = arrayListOf("§5${q.boss} ${q.tier}")
                if (q.bossAlive) out.add("§cBoss is up") else {
                    out.add("§7Mobs left: §f${tracker.mobsLeft ?: "?"}")
                    if (tracker.xpPerKill > 0) out.add(String.format("§7XP per kill: §f%.0f", tracker.xpPerKill))
                }
                if (tracker.averageCycle > 0) out.add("§7Avg cycle: §f${Text.duration(tracker.averageCycle / 1000)}")
                if (tracker.lastKillTime > 0) out.add(
                    "§7Last: §f${tracker.lastSpawnTime / 1000}s spawn, ${tracker.lastKillTime / 1000}s kill"
                )
                out.add("§7Bosses: §f${tracker.bossKills}")
                meterText(q.boss)?.let { out.add("§7RNG meter: §d$it") }
                return out
            }

            override fun enabled() = this@SlayerModule.enabled.value
            override fun visible() = tracker.quest != null
            override fun width(editing: Boolean) = lines(editing).maxOfOrNull { Render.width(it) } ?: 0
            override fun height(editing: Boolean) = 10 * lines(editing).size

            override fun draw(editing: Boolean) {
                lines(editing).forEachIndexed { i, s -> Render.text(s, 0, i * 10) }
            }
        })
    }

    /** The meter's GUI item shows stored and required XP; bosses killed later are added on top. */
    fun meterFrom(title: String, name: String, lore: List<String>): Pair<String, Pair<Double, Double>>? {
        if (!title.endsWith("RNG Meter") || !name.contains("RNG Meter")) return null
        val boss = listOf("Revenant Horror", "Tarantula Broodfather", "Sven Packmaster", "Voidgloom Seraph", "Inferno Demonlord", "Riftstalker Bloodfiend")
            .firstOrNull { title.startsWith(it.substringBefore(' ')) || title.startsWith(it) } ?: return null
        val m = lore.firstNotNullOfOrNull { METER.find(it) } ?: return null
        val stored = Numbers.parse(m.groupValues[1]) ?: return null
        val needed = Numbers.parse(m.groupValues[2]) ?: return null
        return boss to (stored to needed)
    }

    private fun readMeter(c: Container) {
        for (item in c.items) {
            val (boss, values) = meterFrom(c.title, item.name, item.lore) ?: continue
            setMeter(boss, values.first, values.second)
        }
    }

    private fun setMeter(boss: String, stored: Double, needed: Double) {
        if (boss.isEmpty()) return
        val o = JsonObject()
        o.add("stored", JsonPrimitive(stored))
        o.add("needed", JsonPrimitive(needed))
        if (meters().get(boss) == o) return
        meters().add(boss, o)
        ProfileStore.markDirty("rngmeter")
        ProfileStore.flush()
    }

    private fun addMeterXp(boss: String, xp: Long) {
        val o = meters().get(boss)?.takeIf { it.isJsonObject }?.asJsonObject ?: return
        if (o.get("needed").asDouble <= 100) return
        o.add("stored", JsonPrimitive(o.get("stored").asDouble + xp))
        ProfileStore.markDirty("rngmeter")
        ProfileStore.flush()
    }

    private fun meterText(boss: String): String? {
        val o = meters().get(boss)?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
        val needed = o.get("needed").asDouble
        if (needed <= 0) return null
        return String.format("~%.1f%%", (100 * o.get("stored").asDouble / needed).coerceAtMost(100.0))
    }
}
