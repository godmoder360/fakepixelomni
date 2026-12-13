package com.godmoder360.fpomni.dungeons

import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import net.minecraft.client.Minecraft

object PartyHudModule : Module("partyhud", "Party Health HUD", Category.DUNGEONS, "Class, health, absorption and dead status of your party") {
    private val MANA = Regex("([\\d,]+)/([\\d,]+)✎")
    private var mana = ""

    override fun register() {
        on<ChatLineEvent> { e ->
            if (e.actionBar) MANA.find(e.plain)?.let { mana = "${it.groupValues[1]}/${it.groupValues[2]}" }
        }
        HudManager.add(object : HudElement("partyhud", "Dungeon party", 0.01f, 0.35f) {
            override fun enabled() = this@PartyHudModule.enabled.value
            override fun visible() = DungeonState.inDungeon && DungeonState.party.isNotEmpty()
            override fun width(editing: Boolean) = 130
            override fun height(editing: Boolean) = 18 * (if (editing && !visible()) 2 else DungeonState.party.size).coerceAtLeast(1)

            override fun draw(editing: Boolean) {
                if (editing && !visible()) {
                    row(0, "Healer", "Teammate", "8,000❤", 0.8f, 0f, false)
                    row(1, "Mage", "You", "✎ 900/900", 1f, 0.1f, false)
                    return
                }
                val mc = Minecraft.getMinecraft()
                DungeonState.party.forEachIndexed { i, mate ->
                    val entity = mc.theWorld?.playerEntities?.firstOrNull { it.name == mate.name }
                    val health = mate.health
                    val fraction = if (health == null) 0f else health.toFloat() / mate.maxHealth
                    val absorption = if (entity == null) 0f else entity.absorptionAmount / entity.maxHealth
                    var text = health?.let { String.format("%,d❤", it) } ?: "?"
                    // Only your own mana is ever sent to your client.
                    if (mate.name == mc.thePlayer?.name && mana.isNotEmpty()) text += " §b$mana"
                    row(i, mate.cls, mate.name, text, fraction, absorption, mate.dead)
                }
            }

            private fun row(i: Int, cls: String, name: String, text: String, fraction: Float, absorption: Float, dead: Boolean) {
                val y = i * 18
                if (cls.isNotEmpty()) Render.icon("class_${cls.lowercase()}", 0, y, 16)
                Render.text(if (dead) "§7$name §cDEAD" else "$name §a$text", 19, y)
                val color = when {
                    fraction > 0.5f -> 0xFF40C040.toInt()
                    fraction > 0.25f -> 0xFFE0C030.toInt()
                    else -> 0xFFD03030.toInt()
                }
                Render.bar(19, y + 10, 108, 4, if (dead) 0f else fraction, color)
                if (!dead && absorption > 0f) Render.rect(19, y + 14, Math.round(108 * absorption.coerceAtMost(1f)), 2, 0xFFFFD700.toInt())
            }
        })
    }
}
