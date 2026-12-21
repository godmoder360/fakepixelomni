package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Patterns
import com.godmoder360.fpomni.core.Resets
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render

object SkillXpModule : Module("skill_xp", "Skill XP per Hour", Category.GENERAL, "XP gained and XP per hour for the skill you are training") {
    private val idle = setting(Slider("idle", "Pause after (s)", "Time without XP that stops the clock", 60.0, 10.0, 300.0, 10.0))
    private val xp = SkillXp()

    private fun lines(editing: Boolean): List<String> {
        val skill = xp.skills[xp.current] ?: return if (editing) listOf("§3Mining §f12.3k XP", "§7Per hour: §f45.6k") else emptyList()
        return listOf(
            "§3${xp.current} §f${Numbers.coins(skill.total)} XP",
            "§7Per hour: §f${Numbers.coins(skill.perHour)}"
        )
    }

    override fun register() {
        Resets.register("skillxp") { xp.reset() }
        on<ChatLineEvent> { e ->
            if (e.actionBar && SkyBlockState.inSkyBlock) xp.feed(e.plain, System.currentTimeMillis(), Patterns["skill.xp"], (idle.value * 1000).toLong())
        }
        HudManager.add(object : HudElement("skillxp", "Skill XP per hour", 0.01f, 0.2f) {
            override fun enabled() = this@SkillXpModule.enabled.value
            override fun visible() = lines(false).isNotEmpty()
            override fun width(editing: Boolean) = lines(editing).maxOfOrNull { Render.width(it) } ?: 0
            override fun height(editing: Boolean) = 10 * lines(editing).size
            override fun draw(editing: Boolean) {
                lines(editing).forEachIndexed { i, s -> Render.text(s, 0, i * 10) }
            }
        })
    }
}
