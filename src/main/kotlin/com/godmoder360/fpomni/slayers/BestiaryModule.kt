package com.godmoder360.fpomni.slayers

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Patterns
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import com.godmoder360.fpomni.inventory.ContainerEvent
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.item.EntityArmorStand
import net.minecraftforge.event.entity.player.AttackEntityEvent
import net.minecraftforge.event.world.WorldEvent
import net.minecraftforge.fml.common.gameevent.TickEvent

object BestiaryModule : Module("bestiary", "Bestiary Tracker", Category.SLAYERS, "Closest tiers and kills per hour") {
    private class Target(val entity: Entity, var family: String?, var hitAt: Long)

    private val attacked = HashMap<Int, Target>()
    private class Watched(val entity: EntityLivingBase, val family: String)

    /** Named mobs around you, followed until they die. */
    private val watched = HashMap<Int, Watched>()
    private val attributor = KillAttributor()
    private var sessionKills = 0
    private var sessionStart = 0L

    private fun data() = ProfileStore.section("bestiary")

    fun families(): List<Bestiary.Family> = data().entrySet().mapNotNull { (name, v) ->
        val o = v.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
        Bestiary.Family(name, o.get("tier").asInt, o.get("current").asLong, o.get("needed").asLong)
    }

    private fun store(f: Bestiary.Family) {
        val o = JsonObject()
        o.add("tier", JsonPrimitive(f.tier))
        o.add("current", JsonPrimitive(f.current))
        o.add("needed", JsonPrimitive(f.needed))
        data().add(f.name, o)
        ProfileStore.markDirty("bestiary")
    }

    override fun register() {
        on<ContainerEvent> { e ->
            if (!e.container.title.startsWith("Bestiary") && !e.container.title.contains("➜")) return@on
            var changed = false
            for (item in e.container.items) {
                Bestiary.item(item.name, item.lore)?.let {
                    store(it)
                    changed = true
                }
            }
            if (changed) ProfileStore.flush()
        }
        on<ChatLineEvent> { e ->
            if (e.actionBar) return@on
            val (name, tier) = Bestiary.levelUp(e.plain) ?: return@on
            val old = families().firstOrNull { it.name == name } ?: return@on
            // The next tier's size is only shown in the GUI; keep the old one until it is reopened.
            store(Bestiary.Family(name, tier, 0, old.needed))
            ProfileStore.flush()
        }
        on<AttackEntityEvent> { e ->
            if (e.entityPlayer !== Minecraft.getMinecraft().thePlayer) return@on
            val mob = e.target as? EntityLivingBase ?: return@on
            if (mob is EntityArmorStand) return@on
            val target = attacked.getOrPut(mob.entityId) { Target(mob, null, 0) }
            target.hitAt = System.currentTimeMillis()
            if (target.family == null) target.family = familyOf(mob)
        }
        on<TickEvent.ClientTickEvent> {
            checkDeaths()
            checkWatched()
        }
        on<SecondEvent> { watchNearby() }
        on<ChatLineEvent> { e ->
            if (!e.actionBar) return@on
            val m = Patterns["combat.xp"].find(e.plain) ?: return@on
            attributor.xp(m.value, System.currentTimeMillis()).forEach { count(it) }
        }
        on<WorldEvent.Load> {
            attacked.clear()
            watched.clear()
            attributor.clear()
        }

        HudManager.add(object : HudElement("bestiary", "Bestiary", 0.8f, 0.35f) {
            private fun lines(editing: Boolean): List<String> {
                val top = Bestiary.closest(families())
                if (top.isEmpty()) return if (editing) listOf("§2Bestiary", "§7Crypt Ghoul 16: §f455/1,000") else emptyList()
                val out = arrayListOf("§2Bestiary")
                top.forEach { out.add(String.format("§7%s %d: §f%,d/%,d §a%.0f%%", it.name, it.tier + 1, it.current, it.needed, it.fraction * 100)) }
                if (sessionKills > 0) {
                    val hours = (System.currentTimeMillis() - sessionStart).coerceAtLeast(60_000) / 3_600_000.0
                    out.add("§7Kills/h: §f${Math.round(sessionKills / hours)}")
                }
                return out
            }

            override fun enabled() = this@BestiaryModule.enabled.value
            override fun visible() = sessionKills > 0
            override fun width(editing: Boolean) = lines(editing).maxOfOrNull { Render.width(it) } ?: 0
            override fun height(editing: Boolean) = 10 * lines(editing).size

            override fun draw(editing: Boolean) {
                lines(editing).forEachIndexed { i, s -> Render.text(s, 0, i * 10) }
            }
        })
    }

    /** Hypixel-style servers put the name on an armor stand just above the mob. */
    private fun familyOf(mob: Entity): String? {
        val world = Minecraft.getMinecraft().theWorld ?: return null
        val names = data().entrySet().map { it.key }
        val stands = world.getEntitiesWithinAABB(EntityArmorStand::class.java, mob.entityBoundingBox.expand(0.5, 2.0, 0.5))
        return stands.filter { it.hasCustomName() }
            .firstNotNullOfOrNull { Bestiary.matchTag(Text.strip(it.customNameTag), names) }
    }

    private fun checkDeaths() {
        if (attacked.isEmpty()) return
        val now = System.currentTimeMillis()
        val iterator = attacked.values.iterator()
        while (iterator.hasNext()) {
            val t = iterator.next()
            val dead = t.entity.isDead || ((t.entity as? EntityLivingBase)?.health ?: 1f) <= 0f
            if (dead && now - t.hitAt < 3000) {
                if (attributor.claim(t.entity.entityId)) t.family?.let { count(it) }
                iterator.remove()
            } else if (now - t.hitAt > 10_000 || dead) iterator.remove()
        }
    }

    private fun watchNearby() {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld ?: return
        val player = mc.thePlayer ?: return
        if (data().entrySet().isEmpty()) return
        val area = player.entityBoundingBox.expand(32.0, 16.0, 32.0)
        for (mob in world.getEntitiesWithinAABB(EntityLivingBase::class.java, area)) {
            if (mob is EntityArmorStand || mob === player || watched.containsKey(mob.entityId)) continue
            familyOf(mob)?.let { watched[mob.entityId] = Watched(mob, it) }
        }
    }

    private fun checkWatched() {
        if (watched.isEmpty()) return
        val now = System.currentTimeMillis()
        val iterator = watched.entries.iterator()
        while (iterator.hasNext()) {
            val (id, w) = iterator.next()
            // Health reaches zero on a death; an entity that merely left view keeps its health.
            if (w.entity.health <= 0f) {
                attributor.died(id, w.family, now)?.let { count(it) }
                iterator.remove()
            } else if (w.entity.isDead) iterator.remove()
        }
    }

    private fun count(name: String) {
        val f = families().firstOrNull { it.name == name } ?: return
        store(f.copy(current = f.current + 1))
        if (sessionKills++ == 0) sessionStart = System.currentTimeMillis()
    }
}
