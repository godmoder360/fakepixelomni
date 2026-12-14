package com.godmoder360.fpomni.advisor

import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.inventory.LoadoutModule
import net.minecraft.client.Minecraft
import net.minecraft.entity.item.EntityArmorStand
import net.minecraftforge.event.world.WorldEvent
import net.minecraftforge.fml.common.gameevent.TickEvent

object AdvisorModule : Module(
    "advisor", "Setup Advisor", Category.GENERAL, "Warns about wrong gear for what you are doing, and Magic Find bosses"
) {
    private val gearCheck = setting(Toggle("gear", "Activity gear check", "Pet and armor against the tool in hand", true))
    private val mfCheck = setting(Toggle("mf", "Magic Find reminder", "Alert when a rare-drop creature is near", true))

    private val warned = HashMap<String, Long>()
    private val seenBoss = HashSet<Int>()
    private val lowBoss = HashSet<Int>()

    private fun checkGear() {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer ?: return
        if (mc.currentScreen != null || SkyBlockState.location.contains("Catacombs", true)) return
        val cast = player.fishEntity != null
        // Only while actually using the tool.
        if (!cast && !mc.gameSettings.keyBindAttack.isKeyDown) return
        val held = player.heldItem?.let { Text.strip(it.displayName) } ?: return
        val activity = Rules.activityOf(held, cast) ?: return
        val gear = LoadoutModule.gear()
        val problems = Rules.problems(activity, gear.pet, gear.armor ?: emptyList())
        if (problems.isEmpty()) return
        val key = activity.name + problems.joinToString()
        val now = System.currentTimeMillis()
        if (now - (warned[key] ?: 0L) < 120_000) return
        warned[key] = now
        Notifications.show("§c${activity.title}: check your setup", 6)
        problems.forEach { Notifications.show("§e$it", 6, null) }
    }

    /** Reads nametags: your pet's (so it is known without opening /pets) and rare-drop creatures. */
    private fun scan() {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer ?: return
        val world = mc.theWorld ?: return
        val petTag = Regex("\\[Lvl? ?\\d+] ${Regex.escape(player.name)}'s (.+)")
        val area = player.entityBoundingBox.expand(30.0, 15.0, 30.0)
        for (stand in world.getEntitiesWithinAABB(EntityArmorStand::class.java, area)) {
            val tag = Text.strip(stand.displayName.unformattedText)
            petTag.find(tag)?.let { LoadoutModule.remember("pet", it.groupValues[1].trim(' ', '✦')) }
            if (!mfCheck.value) continue
            val boss = Rules.boss(tag) ?: continue
            if (seenBoss.add(stand.entityId)) {
                Notifications.show("§d$boss nearby: switch to your Magic Find setup", 6)
                LoadoutModule.problems("mf").forEach { Notifications.show("§e$it", 6, null) }
            }
            val health = Rules.health(tag)
            if (health != null && health < 0.25 && lowBoss.add(stand.entityId)) {
                Notifications.show("§d$boss is low: Magic Find on NOW", 4)
            }
        }
    }

    override fun register() {
        var ticks = 0
        on<TickEvent.ClientTickEvent> {
            if (gearCheck.value && SkyBlockState.inSkyBlock && ++ticks % 20 == 0) checkGear()
        }
        on<SecondEvent> { if (SkyBlockState.inSkyBlock) scan() }
        on<WorldEvent.Load> {
            seenBoss.clear()
            lowBoss.clear()
        }
    }
}
