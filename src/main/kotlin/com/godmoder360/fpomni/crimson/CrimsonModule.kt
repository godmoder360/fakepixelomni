package com.godmoder360.fpomni.crimson

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import com.godmoder360.fpomni.inventory.ContainerEvent
import com.godmoder360.fpomni.render.WorldRender
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import net.minecraft.client.Minecraft
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.item.EntityArmorStand
import net.minecraft.entity.monster.EntitySkeleton
import net.minecraft.entity.monster.EntityZombie
import net.minecraft.entity.projectile.EntityFireball
import net.minecraft.init.Blocks
import net.minecraft.item.Item
import net.minecraft.item.EnumDyeColor
import net.minecraft.block.BlockColored
import net.minecraft.util.BlockPos
import net.minecraft.util.AxisAlignedBB
import net.minecraftforge.client.event.RenderWorldLastEvent
import net.minecraftforge.fml.common.gameevent.TickEvent
import java.text.SimpleDateFormat
import java.util.Date

object CrimsonModule : Module("crimson", "Crimson Isle Helper", Category.CRIMSON, "Faction quests, Kuudra tier, Dojo belt and Dojo guides") {
    private val quests = setting(Toggle("quests", "Quest list", "Show today's faction quests", true))
    private val dojo = setting(Toggle("dojo", "Dojo guides", "Visual aids during Dojo challenges", true))

    private var test: String? = null
    private var testStart = 0L
    private var kuudraTier = ""
    private var ticks = 0
    private var woolSince = HashMap<BlockPos, Long>()
    private var openings: List<DojoMath.Cell> = emptyList()
    private var danger = false
    private val KUUDRA = Regex("Kuudra's Hollow \\(T(\\d)\\)")

    private fun data() = ProfileStore.section("crimson")
    private fun today() = SimpleDateFormat("yyyy-MM-dd").format(Date())

    private fun onIsle() = SkyBlockState.tabLines.any { it == "Area: Crimson Isle" || it.startsWith("Faction Quests") } ||
        SkyBlockState.location.contains("Dojo") || test != null

    override fun register() {
        on<SecondEvent> {
            test = CrimsonLogic.activeTest(SkyBlockState.sidebar).also { now ->
                if (now != test) {
                    testStart = System.currentTimeMillis()
                    woolSince.clear()
                    openings = emptyList()
                    danger = false
                }
            }
            SkyBlockState.sidebar.firstNotNullOfOrNull { KUUDRA.find(it) }?.let { kuudraTier = "T${it.groupValues[1]}" }
            saveQuests(CrimsonLogic.tasks(SkyBlockState.tabLines))
        }
        on<ContainerEvent> { e ->
            for (item in e.container.items) {
                val (name, score) = CrimsonLogic.score(item.name, item.lore) ?: continue
                val scores = data().getAsJsonObject("dojo") ?: JsonObject().also { data().add("dojo", it) }
                scores.add(name, JsonPrimitive(score))
                ProfileStore.markDirty("crimson")
            }
        }
        on<ChatLineEvent> { e ->
            if (!e.actionBar && e.plain.startsWith("You completed your") && e.plain.contains("quest!")) ProfileStore.markDirty("crimson")
        }
        on<TickEvent.ClientTickEvent> {
            if (!dojo.value || ++ticks % 2 != 0) return@on
            when (test) {
                "Mastery" -> scanWool(EnumDyeColor.YELLOW)
                "Swiftness" -> scanWool(EnumDyeColor.LIME)
                "Stamina" -> scanWall()
                "Tenacity" -> scanFireballs()
            }
        }
        on<RenderWorldLastEvent> { if (dojo.value && test != null) guides(it.partialTicks) }

        HudManager.add(object : HudElement("crimson", "Crimson Isle", 0.8f, 0.45f) {
            override fun enabled() = this@CrimsonModule.enabled.value
            override fun visible() = SkyBlockState.inSkyBlock && onIsle() && lines(false).isNotEmpty()
            override fun width(editing: Boolean) = lines(editing).maxOfOrNull { Render.width(it) } ?: 0
            override fun height(editing: Boolean) = 10 * lines(editing).size

            override fun draw(editing: Boolean) {
                lines(editing).forEachIndexed { i, s -> Render.text(s, 0, i * 10) }
            }
        })
        HudManager.add(object : HudElement("dojo", "Dojo guide", 0.35f, 0.58f) {
            override fun enabled() = this@CrimsonModule.enabled.value && dojo.value
            override fun visible() = test != null
            override fun width(editing: Boolean) = dojoLines(editing).maxOf { Render.width(it) }
            override fun height(editing: Boolean) = 10 * dojoLines(editing).size

            override fun draw(editing: Boolean) {
                dojoLines(editing).forEachIndexed { i, s -> Render.text(s, 0, i * 10) }
            }
        })
    }

    private fun saveQuests(tasks: List<CrimsonLogic.Task>) {
        if (tasks.isEmpty()) return
        val array = JsonArray()
        for (t in tasks) {
            val o = JsonObject()
            o.add("name", JsonPrimitive(t.name))
            o.add("amount", JsonPrimitive(t.amount))
            o.add("done", JsonPrimitive(t.done))
            array.add(o)
        }
        if (data().get("quests") == array && data().get("date")?.asString == today()) return
        data().add("quests", array)
        data().add("date", JsonPrimitive(today()))
        ProfileStore.markDirty("crimson")
        ProfileStore.flush()
    }

    private fun lines(editing: Boolean): List<String> {
        val out = ArrayList<String>()
        if (quests.value && data().get("date")?.asString == today()) {
            out.add("§6Faction quests")
            data().getAsJsonArray("quests")?.forEach {
                val o = it.asJsonObject
                val amount = o.get("amount").asInt
                out.add("${if (o.get("done").asBoolean) "§a✔" else "§c✖"} §7${o.get("name").asString}${if (amount > 1) " x$amount" else ""}")
            }
        }
        if (kuudraTier.isNotEmpty()) out.add("§7Last Kuudra tier: §c$kuudraTier")
        val scores = data().getAsJsonObject("dojo")
        if (scores != null) {
            val total = scores.entrySet().sumOf { it.value.asInt }
            val next = CrimsonLogic.nextBelt(total)?.let { " §8(${it.second} to ${it.first})" } ?: ""
            out.add("§7Dojo: §f$total §7${CrimsonLogic.belt(total)} belt$next")
        }
        if (editing && out.isEmpty()) out.add("§6Faction quests")
        return out
    }

    private fun dojoLines(editing: Boolean): List<String> {
        val name = test ?: return listOf("§eDojo guide", "§7Test tips appear here")
        val out = arrayListOf("§eTest of $name §f${(System.currentTimeMillis() - testStart) / 1000}s", "§7${CrimsonLogic.TIPS[name]}")
        if (!editing && name == "Tenacity" && danger) out.add("§c§l» Move!")
        if (!editing && name == "Discipline") {
            val target = Minecraft.getMinecraft().objectMouseOver?.entityHit as? EntityZombie
            val helmet = target?.getEquipmentInSlot(4)?.item
            val sword = helmet?.let { CrimsonLogic.sword(Item.itemRegistry.getNameForObject(it).resourcePath) }
            if (sword != null) out.add("§b» Use the $sword")
        }
        return out
    }

    /** Remembers when each wool block of the wanted colour appeared near you. */
    private fun scanWool(color: EnumDyeColor) {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld ?: return
        val player = mc.thePlayer ?: return
        val center = BlockPos(player.posX, player.posY, player.posZ)
        val found = HashMap<BlockPos, Long>()
        val now = System.currentTimeMillis()
        for (x in -16..16) for (y in -3..10) for (z in -16..16) {
            val pos = center.add(x, y, z)
            val state = world.getBlockState(pos)
            if (state.block !== Blocks.wool || state.getValue(BlockColored.COLOR) != color) continue
            found[pos] = woolSince[pos] ?: now
        }
        woolSince = found
    }

    private fun scanWall() {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld ?: return
        val player = mc.thePlayer ?: return
        openings = DojoMath.gaps(
            Math.floor(player.posX).toInt(), Math.floor(player.posY + 0.1).toInt(), Math.floor(player.posZ).toInt()
        ) { x, y, z -> !world.isAirBlock(BlockPos(x, y, z)) }
    }

    private fun fireballs(): List<EntityFireball> {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer ?: return emptyList()
        val area = player.entityBoundingBox.expand(30.0, 20.0, 30.0)
        return mc.theWorld?.getEntitiesWithinAABB(EntityFireball::class.java, area) ?: emptyList()
    }

    private fun threatens(ball: EntityFireball): Boolean {
        val player = Minecraft.getMinecraft().thePlayer ?: return false
        val miss = DojoMath.closestApproach(
            ball.posX, ball.posY, ball.posZ,
            ball.posX - ball.lastTickPosX, ball.posY - ball.lastTickPosY, ball.posZ - ball.lastTickPosZ,
            player.posX, player.posY + 1.0, player.posZ
        )
        return miss != null && miss < 2.0
    }

    private fun scanFireballs() {
        danger = fireballs().any { threatens(it) }
    }

    private fun blockBox(x: Int, y: Int, z: Int) =
        AxisAlignedBB(x.toDouble(), y.toDouble(), z.toDouble(), x + 1.0, y + 1.0, z + 1.0)

    private fun guides(partial: Float) {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld ?: return
        val player = mc.thePlayer ?: return
        when (test) {
            // Oldest yellow block first: it is the next one to turn red.
            "Mastery" -> woolSince.entries.sortedBy { it.value }.forEachIndexed { i, e ->
                val p = e.key
                val color = if (i == 0) 0xFF00FF00.toInt() else 0x80FFFF00.toInt()
                WorldRender.box(blockBox(p.x, p.y, p.z), color, partial)
                WorldRender.label("§f${i + 1}", p.x + 0.5, p.y + 1.3, p.z + 0.5, partial)
            }
            // Newest lime block first: it is the one to step to.
            "Swiftness" -> woolSince.entries.sortedByDescending { it.value }.take(2).forEachIndexed { i, e ->
                val p = e.key
                WorldRender.box(blockBox(p.x, p.y, p.z), if (i == 0) 0xFF00FF00.toInt() else 0x8000AA00.toInt(), partial)
                if (i == 0) WorldRender.label("§aNext", p.x + 0.5, p.y + 1.3, p.z + 0.5, partial)
            }
            "Stamina" -> openings.forEach { WorldRender.box(blockBox(it.x, it.y, it.z), 0xFF00FFAA.toInt(), partial) }
            "Tenacity" -> for (ball in fireballs()) {
                val color = if (threatens(ball)) 0xFFFF0000.toInt() else 0x80FFAA00.toInt()
                WorldRender.box(ball.entityBoundingBox.expand(0.2, 0.2, 0.2), color, partial)
            }
            "Force" -> for (stand in world.getEntitiesWithinAABB(EntityArmorStand::class.java, player.entityBoundingBox.expand(20.0, 8.0, 20.0))) {
                val points = Text.strip(stand.customNameTag).trim().toIntOrNull() ?: continue
                val box = stand.entityBoundingBox.offset(0.0, -1.0, 0.0).expand(0.2, 0.5, 0.2)
                WorldRender.box(box, if (points > 0) 0xFF00FF00.toInt() else 0xFFFF0000.toInt(), partial)
            }
            // A box where the skeleton will be in a few ticks, to aim ahead of its movement.
            "Control" -> for (mob in world.getEntitiesWithinAABB(EntitySkeleton::class.java, player.entityBoundingBox.expand(20.0, 8.0, 20.0))) {
                val dx = (mob.posX - mob.lastTickPosX) * 4
                val dz = (mob.posZ - mob.lastTickPosZ) * 4
                WorldRender.box(headBox(mob).offset(dx, 0.0, dz), 0xFF00FFFF.toInt(), partial)
            }
        }
    }

    private fun headBox(mob: EntityLivingBase): AxisAlignedBB {
        val y = mob.posY + mob.eyeHeight
        return AxisAlignedBB(mob.posX - 0.3, y - 0.3, mob.posZ - 0.3, mob.posX + 0.3, y + 0.3, mob.posZ + 0.3)
    }
}
