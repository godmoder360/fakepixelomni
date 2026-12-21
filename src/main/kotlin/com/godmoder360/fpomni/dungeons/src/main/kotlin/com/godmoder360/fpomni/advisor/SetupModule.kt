package com.godmoder360.fpomni.advisor

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.fishing.SeaCreatureCounter
import com.godmoder360.fpomni.inventory.LoadoutModule
import net.minecraft.block.Block
import net.minecraft.client.Minecraft
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.item.EntityArmorStand
import net.minecraft.util.BlockPos
import net.minecraft.util.MovingObjectPosition
import net.minecraftforge.event.entity.player.AttackEntityEvent
import net.minecraftforge.event.world.WorldEvent
import net.minecraftforge.fml.common.gameevent.TickEvent
import java.io.File

/** The bundled rules, or the player's edited copy. */
object SetupData {
    fun userFile() = File(GameData.configDir, "setups.json")

    val rules: SetupRules by lazy {
        val custom = userFile().takeIf { it.isFile }?.let { f ->
            try {
                SetupRules(com.google.gson.JsonParser().parse(f.readText(Charsets.UTF_8)).asJsonObject)
            } catch (e: Exception) {
                null
            }
        }
        custom ?: SetupRules(GameData.items.json("data/setups.json") ?: com.google.gson.JsonObject())
    }
}

object SetupModule : Module("setup", "Activity Setup Reminder", Category.GENERAL, "Warns when your pet, armor or tool does not fit what you are doing") {
    private val tools = setting(Toggle("tools", "Check held tool", "Also warn about the item in your hand", true))
    private val repeat = setting(Slider("repeat", "Remind every (min)", "How long before the same warning shows again", 5.0, 1.0, 30.0))

    private val detector = ActivityDetector()
    private val warned = HashMap<String, Long>()
    private var lastBlock: BlockPos? = null
    private var waterTicks = 0
    private var petHinted = false

    private fun activityOf(name: String): Activity? = when (name) {
        "stone", "cobblestone", "coal_ore", "iron_ore", "gold_ore", "redstone_ore", "lit_redstone_ore",
        "lapis_ore", "diamond_ore", "emerald_ore", "quartz_ore", "prismarine", "stained_hardened_clay",
        "stained_glass", "stained_glass_pane", "obsidian", "end_stone", "glowstone", "netherrack" -> Activity.MINING
        "log", "log2" -> Activity.FORAGING
        "wheat", "carrots", "potatoes", "nether_wart", "pumpkin", "melon_block", "reeds", "cactus",
        "cocoa", "brown_mushroom", "red_mushroom" -> Activity.FARMING
        else -> null
    }

    private fun location() = SkyBlockState.location

    private fun inDungeon() = location().contains("Catacombs")

    private fun acted(activity: Activity) {
        val real = when {
            inDungeon() -> Activity.DUNGEONS
            activity == Activity.COMBAT && SkyBlockState.sidebar.any { it.contains("Slayer Quest") } -> Activity.SLAYER
            else -> activity
        }
        detector.action(real, System.currentTimeMillis())?.let { check(it) }
    }

    private fun check(activity: Activity) {
        val gear = LoadoutModule.gear()
        val saved = LoadoutModule.loadouts().firstOrNull { it.name == activity.key }
        val problems = if (saved != null) {
            saved.problems(gear)
        } else {
            val held = Minecraft.getMinecraft().thePlayer?.heldItem?.let { Text.strip(it.displayName) }
            // Dungeons use pickaxes and other off-activity items on purpose.
            val checked = held.takeIf { tools.value && activity != Activity.DUNGEONS }
            SetupData.rules.problems(activity, gear.pet, gear.armor ?: emptyList(), checked)
        }
        if (gear.pet == null && !petHinted) {
            petHinted = true
            Notifications.show("§7Open /pets once so your pet can be checked", 5, null)
        }
        if (problems.isEmpty()) return
        val now = System.currentTimeMillis()
        val id = "${activity.key}:${problems.joinToString()}"
        if (now - (warned[id] ?: 0L) < repeat.value * 60_000) return
        warned[id] = now
        Notifications.show("§cCheck your ${activity.key} setup", 6)
        problems.forEach { Notifications.show("§e$it", 6, null) }
    }

    private fun tick() {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld ?: return
        val player = mc.thePlayer ?: return
        if (!SkyBlockState.inSkyBlock) return
        val hook = player.fishEntity
        if (hook != null && !inDungeon() && (hook.isInWater || hook.isInLava)) {
            // One action for every two seconds with the line in the water or lava.
            if (++waterTicks % 40 == 0) acted(Activity.FISHING)
        }
        // Breaking blocks in a dungeon says nothing about what you are doing.
        if (inDungeon()) return
        val target = mc.objectMouseOver
        if (mc.currentScreen != null || !mc.gameSettings.keyBindAttack.isKeyDown ||
            target == null || target.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
        ) return
        val pos = target.blockPos
        if (pos == lastBlock) return
        lastBlock = pos
        val name = Block.blockRegistry.getNameForObject(world.getBlockState(pos).block)?.resourcePath ?: return
        activityOf(name)?.let { acted(it) }
    }

    override fun register() {
        on<TickEvent.ClientTickEvent> { tick() }
        on<AttackEntityEvent> { e ->
            val target = e.target
            if (SkyBlockState.inSkyBlock && target is EntityLivingBase && target !is EntityArmorStand) acted(Activity.COMBAT)
        }
        on<WorldEvent.Load> {
            detector.clear()
            lastBlock = null
            waterTicks = 0
        }
        Commands.register("setup", "/fpomni setup write - edit the setup rules") { args, reply ->
            if (args.firstOrNull() == "write") {
                val text = javaClass.getResourceAsStream("/assets/fpomni/data/setups.json")?.bufferedReader()?.use { it.readText() }
                val file = SetupData.userFile()
                if (file.exists()) reply("Already there: ${file.path}")
                else if (text != null) {
                    file.absoluteFile.parentFile.mkdirs()
                    file.writeText(text)
                    reply("Wrote ${file.path}; edit it and restart")
                }
            } else {
                reply("Save a setup named after an activity to use your own list:")
                reply("/fpomni loadout save mining|farming|foraging|fishing|combat|slayer|dungeons|mf")
            }
        }
    }
}

object MagicFindModule : Module("magicfind", "Magic Find Reminder", Category.GENERAL, "Reminds you to swap gear when an easy boss with rare drops appears") {
    private var tags = SeaCreatureCounter(emptyList())
    private var messages: Map<String, String> = emptyMap()
    private val seen = HashSet<Int>()
    private val recent = HashMap<String, Long>()

    private fun remind(name: String) {
        val now = System.currentTimeMillis()
        if (now - (recent[name] ?: 0L) < 60_000) return
        val saved = LoadoutModule.loadouts().firstOrNull { it.name == "mf" }
        val problems = saved?.problems(LoadoutModule.gear())
        // Already wearing the saved magic find setup.
        if (problems != null && problems.isEmpty()) return
        recent[name] = now
        Notifications.show("§d$name! Switch to your magic find setup", 6)
        problems?.forEach { Notifications.show("§e$it", 6, null) }
    }

    override fun register() {
        val bosses = SetupData.rules.magicFind
        tags = SeaCreatureCounter(bosses)
        messages = GameData.items.json("data/sea_creatures.json")?.getAsJsonObject("messages")?.entrySet()
            ?.associate { it.key to it.value.asString }?.filterValues { it in bosses } ?: emptyMap()

        on<ChatLineEvent> { e -> if (!e.actionBar) messages[e.plain.trim()]?.let { remind(it) } }
        on<SecondEvent> {
            val mc = Minecraft.getMinecraft()
            val world = mc.theWorld ?: return@on
            val player = mc.thePlayer ?: return@on
            if (!SkyBlockState.inSkyBlock) return@on
            val area = player.entityBoundingBox.expand(30.0, 30.0, 30.0)
            for (stand in world.getEntitiesWithinAABB(EntityArmorStand::class.java, area)) {
                if (!stand.hasCustomName() || stand.entityId in seen) continue
                val name = tags.match(Text.strip(stand.customNameTag)) ?: continue
                seen.add(stand.entityId)
                remind(name)
            }
        }
        on<WorldEvent.Load> {
            seen.clear()
            recent.clear()
        }
    }
}
