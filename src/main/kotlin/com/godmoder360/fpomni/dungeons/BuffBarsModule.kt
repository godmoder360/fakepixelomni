package com.godmoder360.fpomni.dungeons

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import com.godmoder360.fpomni.inventory.ItemReader
import net.minecraft.client.Minecraft
import net.minecraftforge.event.entity.player.PlayerInteractEvent
import net.minecraftforge.event.world.WorldEvent

object BuffBarsModule : Module("buffbars", "Buff Bars", Category.DUNGEONS, "Wither Shield, Ragnarock, Ice Spray and Tuba timers") {
    private val shield = setting(Slider("shield", "Wither Shield seconds", "Absorption duration", 5.0, 1.0, 15.0))
    private val ragnarock = setting(Slider("ragnarock", "Ragnarock seconds", "Strength window after the 3s wind-up", 10.0, 1.0, 30.0))
    private val iceSpray = setting(Slider("icespray", "Ice Spray seconds", "Freeze duration", 5.0, 1.0, 15.0))
    private val tuba = setting(Slider("tuba", "Weird Tuba seconds", "Buff duration", 20.0, 1.0, 60.0))
    private val weirderTuba = setting(Slider("weirdertuba", "Weirder Tuba seconds", "Buff duration", 30.0, 1.0, 60.0))

    private val timers = BuffTimers()
    private val CANCELLED = Regex("^Ragnarock was cancelled")

    private fun ms(s: Slider) = (s.value * 1000).toLong()

    /** Starts the timer that belongs to a right-clicked item, judged by id and lore. */
    fun use(id: String, lore: List<String>, now: Long) {
        when {
            id == "RAGNAROCK_AXE" -> timers.start("rag", "§cRagnarock", now, 3000, ms(ragnarock), 20_000)
            id == "ICE_SPRAY_WAND" || id == "STARRED_ICE_SPRAY_WAND" -> timers.start("ice", "§bIce Spray", now, 0, ms(iceSpray), ms(iceSpray))
            id == "WEIRD_TUBA" -> timers.start("tuba", "§eWeird Tuba", now, 0, ms(tuba), ms(tuba))
            id == "WEIRDER_TUBA" -> timers.start("tuba", "§eWeirder Tuba", now, 0, ms(weirderTuba), ms(weirderTuba))
            lore.any { it.contains("Wither Shield") || it.contains("Wither Impact") } ->
                timers.start("shield", "§6Wither Shield", now, 0, ms(shield), ms(shield))
        }
    }

    override fun register() {
        on<PlayerInteractEvent> { e ->
            if (e.action == PlayerInteractEvent.Action.LEFT_CLICK_BLOCK) return@on
            val player = Minecraft.getMinecraft().thePlayer
            if (e.entityPlayer !== player) return@on
            val stack = player?.heldItem ?: return@on
            use(ItemReader.id(stack), ItemReader.lore(stack), System.currentTimeMillis())
        }
        on<ChatLineEvent> { e -> if (!e.actionBar && CANCELLED.containsMatchIn(e.plain.trim())) timers.cancel("rag") }
        on<WorldEvent.Load> { timers.clear() }

        HudManager.add(object : HudElement("buffbars", "Buff bars", 0.42f, 0.66f) {
            private fun shown(editing: Boolean): List<BuffTimers.State> {
                val live = timers.states(System.currentTimeMillis())
                return if (editing && live.isEmpty()) listOf(
                    BuffTimers.State("p", "§cRagnarock", BuffTimers.Phase.ACTIVE, 0.7f, 7.0)
                ) else live
            }

            override fun enabled() = this@BuffBarsModule.enabled.value
            override fun visible() = shown(false).isNotEmpty()
            override fun width(editing: Boolean) = 110
            override fun height(editing: Boolean) = 15 * shown(editing).size.coerceAtLeast(1)

            override fun draw(editing: Boolean) {
                shown(editing).forEachIndexed { i, s ->
                    val note = when (s.phase) {
                        BuffTimers.Phase.WINDUP -> " §7casting"
                        BuffTimers.Phase.COOLDOWN -> " §8cooldown"
                        BuffTimers.Phase.ACTIVE -> ""
                    }
                    Render.text("${s.label}$note §f${String.format("%.1f", s.seconds)}s", 0, i * 15)
                    val color = when (s.phase) {
                        BuffTimers.Phase.WINDUP -> 0xFFD0D0D0.toInt()
                        BuffTimers.Phase.ACTIVE -> 0xFF40D0FF.toInt()
                        BuffTimers.Phase.COOLDOWN -> 0xFF606060.toInt()
                    }
                    Render.bar(0, i * 15 + 10, 110, 3, s.fraction, color)
                }
            }
        })
    }
}
