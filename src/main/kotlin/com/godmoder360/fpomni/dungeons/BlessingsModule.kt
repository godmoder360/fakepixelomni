package com.godmoder360.fpomni.dungeons

import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import com.google.gson.JsonObject
import net.minecraftforge.event.world.WorldEvent
import java.io.File

object BlessingsModule : Module("blessings", "Blessings, Mimic & Prince", Category.DUNGEONS, "Blessing stat totals and bonus-score mobs") {
    private val paul = setting(Toggle("paul", "Paul's Benediction active", "Mayor perk: blessings are 25% stronger", false))
    private val forbidden = setting(Slider("forbidden", "Forbidden Blessing level", "Your essence shop perk, 1% per level", 0.0, 0.0, 10.0))
    private val faker = setting(Slider("faker", "Faker level", "Mimic Shard, 1% per level", 0.0, 0.0, 10.0))

    private fun strength() = Blessings.strength(
        Blessings.floor(SkyBlockState.location), paul.value, forbidden.value.toInt(), faker.value.toInt()
    )

    private val blessings = Blessings()
    private var table = JsonObject()
    private var mimic = false
    private var prince = false

    override fun register() {
        // A config/fpomni/blessings.json replaces the built-in numbers.
        val own = File(GameData.configDir, "blessings.json")
        table = if (own.isFile) JsonStore.read(own) else GameData.items.json("data/blessings.json") ?: JsonObject()

        on<WorldEvent.Load> {
            blessings.clear()
            mimic = false
            prince = false
        }
        on<ChatLineEvent> { e ->
            if (e.actionBar || !DungeonState.inDungeon) return@on
            val line = e.plain.trim()
            blessings.pickup(line)
            if (line.startsWith("A Prince falls.") || Regex("(?i)\\bprince (killed|dead)\\b").containsMatchIn(line)) prince = true
            if (Regex("(?i)\\bmimic (killed|dead)\\b").containsMatchIn(line)) mimic = true
        }
        on<SecondEvent> { if (DungeonState.inDungeon) blessings.footer(SkyBlockState.tabFooter) }

        HudManager.add(object : HudElement("blessings", "Blessings", 0.01f, 0.65f) {
            private fun lines(editing: Boolean): List<String> {
                if (editing && !DungeonState.inDungeon) return listOf("§dBlessings", "§7Strength §a+40 §ex1.20", "§7Mimic §c✘ §7Prince §c✘")
                val out = ArrayList<String>()
                if (blessings.current().isNotEmpty()) {
                    out.add("§d" + blessings.current().entries.joinToString(" §8| §d") { "${it.key} ${it.value}" })
                    for ((stat, bonus) in blessings.stats(table, strength())) {
                        var line = "§7$stat"
                        if (bonus.flat > 0) line += " §a+${Math.round(bonus.flat)}"
                        if (bonus.percent > 0) line += String.format(" §ex%.2f", 1 + bonus.percent / 100)
                        out.add(line)
                    }
                }
                out.add("§7Mimic ${if (mimic) "§a✔" else "§c✘"} §7Prince ${if (prince) "§a✔" else "§c✘"}")
                return out
            }

            override fun enabled() = this@BlessingsModule.enabled.value
            override fun visible() = DungeonState.inDungeon
            override fun width(editing: Boolean) = lines(editing).maxOf { Render.width(it) }
            override fun height(editing: Boolean) = 10 * lines(editing).size

            override fun draw(editing: Boolean) {
                lines(editing).forEachIndexed { i, s -> Render.text(s, 0, i * 10) }
            }
        })
    }
}
