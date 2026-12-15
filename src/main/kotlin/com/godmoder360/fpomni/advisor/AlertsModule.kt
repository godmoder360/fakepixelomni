package com.godmoder360.fpomni.advisor

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import net.minecraft.client.Minecraft
import net.minecraftforge.event.world.WorldEvent

object AlertsModule : Module("alerts", "Inventory & Buff Alerts", Category.GENERAL, "Full inventory, and Booster Cookie or God Potion running out") {
    private val inventory = setting(Toggle("inventory", "Full inventory", "Warn when no slot is free", true))
    private val buffs = setting(Toggle("buffs", "Buff expiry", "Warn before Cookie Buff or God Potion ends", true))
    private val minutes = setting(Slider("minutes", "Warn before (min)", "How early to warn about buffs", 60.0, 5.0, 720.0, 5.0))

    private var full = false
    private val warned = HashSet<String>()

    override fun register() {
        on<SecondEvent> {
            val player = Minecraft.getMinecraft().thePlayer ?: return@on
            if (!SkyBlockState.inSkyBlock) return@on
            val now = player.inventory.mainInventory.all { it != null }
            if (now && !full && inventory.value) Notifications.show("§cInventory full!", 4)
            full = now
            if (!buffs.value) return@on
            for ((name, left) in Buffs.remaining(SkyBlockState.tabFooter)) {
                if (left > minutes.value * 60) warned.remove(name)
                else if (warned.add(name)) Notifications.show("§e$name runs out in ${left / 60}m", 8)
            }
        }
        on<WorldEvent.Load> { full = false }
    }
}
