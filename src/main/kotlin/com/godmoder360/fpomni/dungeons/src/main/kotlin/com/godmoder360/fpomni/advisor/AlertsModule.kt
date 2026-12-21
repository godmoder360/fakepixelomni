package com.godmoder360.fpomni.advisor

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import net.minecraft.client.Minecraft
import net.minecraftforge.event.world.WorldEvent

object AlertsModule : Module("alerts", "Inventory & Buff Alerts", Category.GENERAL, "Full inventory, and Booster Cookie or God Potion running out") {
    private val inventory = setting(Toggle("inventory", "Full inventory", "Warn when no slot is free", true))
    private val buffs = setting(Toggle("buffs", "Buff expiry", "Warn before Cookie Buff or God Potion ends", true))
    private val minutes = setting(Slider("minutes", "Warn before (min)", "How early to warn about buffs", 60.0, 5.0, 720.0, 5.0))

    private val trades = setting(Toggle("trades", "Trade requests", "Alert when someone sends you a trade request", true))
    private val purseLimit = setting(Slider("purse", "Purse above (millions)", "Warn when your purse holds this much (0 = off)", 0.0, 0.0, 1000.0, 10.0))

    private var richWarned = false
    private var full = false
    private val warned = HashSet<String>()

    override fun register() {
        on<SecondEvent> {
            val player = Minecraft.getMinecraft().thePlayer ?: return@on
            if (!SkyBlockState.inSkyBlock) return@on
            val now = player.inventory.mainInventory.all { it != null }
            if (now && !full && inventory.value) Notifications.show("§cInventory full!", 4)
            full = now
            val purse = SkyBlockState.purse()
            val limit = purseLimit.value * 1_000_000
            if (purse != null && limit > 0) {
                if (purse >= limit && !richWarned) {
                    richWarned = true
                    Notifications.show("§6Purse is high: bank your coins", 6)
                } else if (purse < limit * 0.9) richWarned = false
            }
            if (!buffs.value) return@on
            for ((name, left) in Buffs.remaining(SkyBlockState.tabFooter)) {
                if (left > minutes.value * 60) warned.remove(name)
                else if (warned.add(name)) Notifications.show("§e$name runs out in ${left / 60}m", 8)
            }
        }
        on<ChatLineEvent> { e ->
            if (trades.value && !e.actionBar && e.plain.contains("has sent you a trade request")) {
                Notifications.show("§aTrade request: ${e.plain.trim().substringBefore(" has sent")}", 6)
            }
        }
        on<WorldEvent.Load> { full = false }
    }
}
