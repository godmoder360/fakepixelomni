package com.godmoder360.fpomni.fishing

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.Resets
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import net.minecraft.client.Minecraft
import net.minecraft.entity.item.EntityArmorStand
import net.minecraftforge.event.world.WorldEvent
import net.minecraftforge.fml.common.gameevent.TickEvent

object SeaCreatureModule : Module("seacreatures", "Sea Creature Counter", Category.FISHING, "Counts nearby sea creatures and their despawn time") {
    private val radius = setting(Slider("radius", "Radius", "Blocks around you to count", 30.0, 5.0, 64.0))
    private val warnAt = setting(Slider("warn", "Warn at", "Alert when this many are nearby", 20.0, 1.0, 100.0))
    private val lifetime = setting(Slider("lifetime", "Despawn seconds", "Time before a creature despawns", 300.0, 30.0, 600.0, 10.0))
    private val sound = setting(Toggle("sound", "Alert sound", "Play a sound with the warning", true))

    private var counter = SeaCreatureCounter(emptyList())
    private var messages: Map<String, String> = emptyMap()
    private var bobberX = 0.0
    private var bobberZ = 0.0
    private var bobberAt = 0L

    override fun register() {
        val json = GameData.items.json("data/sea_creatures.json")
        counter = SeaCreatureCounter(json?.getAsJsonArray("names")?.map { it.asString } ?: emptyList())

        messages = json?.getAsJsonObject("messages")?.entrySet()?.associate { it.key to it.value.asString } ?: emptyMap()

        Resets.register("seacreatures") { counter.clear() }
        on<WorldEvent.Load> { counter.clear() }
        on<TickEvent.ClientTickEvent> {
            val hook = Minecraft.getMinecraft().thePlayer?.fishEntity ?: return@on
            bobberX = hook.posX
            bobberZ = hook.posZ
            bobberAt = System.currentTimeMillis()
        }
        on<ChatLineEvent> { e ->
            if (e.actionBar) return@on
            val name = messages[e.plain.trim()] ?: return@on
            val now = System.currentTimeMillis()
            if (now - bobberAt < 3_000) counter.caught(name, now, bobberX, bobberZ)
        }
        on<SecondEvent> {
            val mc = Minecraft.getMinecraft()
            val world = mc.theWorld ?: return@on
            val player = mc.thePlayer ?: return@on
            if (!SkyBlockState.inSkyBlock) return@on
            val nearby = HashMap<Int, String>()
            val area = player.entityBoundingBox.expand(radius.value, radius.value, radius.value)
            for (stand in world.getEntitiesWithinAABB(EntityArmorStand::class.java, area)) {
                if (!stand.hasCustomName()) continue
                val name = counter.match(Text.strip(stand.customNameTag)) ?: continue
                nearby[stand.entityId] = name
                counter.claim(stand.entityId, name, System.currentTimeMillis(), stand.posX, stand.posZ)
            }
            if (counter.update(nearby, System.currentTimeMillis(), warnAt.value.toInt())) {
                Notifications.show("§c${counter.count} sea creatures nearby!", 5, if (sound.value) "alert" else null)
            }
        }
        HudManager.add(object : HudElement("seacreatures", "Sea creatures", 0.8f, 0.65f) {
            private fun lines(editing: Boolean): List<String> {
                if (counter.count == 0) return if (editing) listOf("§3Sea creatures: §f5/20", "§7Oldest: §fSea Walker 3m 10s") else emptyList()
                val color = if (counter.count >= warnAt.value) "§c" else "§f"
                val own = if (counter.mineCount > 0) " §7(${counter.mineCount} yours)" else ""
                val out = arrayListOf("§3Sea creatures: $color${counter.count}/${warnAt.value.toInt()}$own")
                counter.oldestMine(System.currentTimeMillis(), (lifetime.value * 1000).toLong())?.let { (who, left) ->
                    out.add("§7Your oldest: §f${who.name} ${Text.duration(left / 1000)}")
                }
                counter.oldest(System.currentTimeMillis(), (lifetime.value * 1000).toLong())?.let { (who, left) ->
                    out.add("§7Oldest: §f${who.name} ${Text.duration(left / 1000)}")
                }
                return out
            }

            override fun enabled() = this@SeaCreatureModule.enabled.value
            override fun visible() = counter.count > 0
            override fun width(editing: Boolean) = lines(editing).maxOfOrNull { Render.width(it) } ?: 0
            override fun height(editing: Boolean) = 10 * lines(editing).size

            override fun draw(editing: Boolean) {
                lines(editing).forEachIndexed { i, s -> Render.text(s, 0, i * 10) }
            }
        })
    }
}
