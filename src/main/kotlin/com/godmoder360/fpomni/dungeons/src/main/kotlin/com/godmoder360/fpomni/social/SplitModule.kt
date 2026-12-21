package com.godmoder360.fpomni.social

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Resets
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.data.Container
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.gui.Panel
import com.godmoder360.fpomni.inventory.ContainerWatcher
import com.google.gson.JsonPrimitive
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.inventory.GuiContainer
import net.minecraftforge.client.event.GuiScreenEvent
import org.lwjgl.input.Mouse

object SplitModule : Module("loot_split", "Trade & Loot Split", Category.SOCIAL, "Values trades and reward chests; splits session loot") {
    private val party = setting(Slider("party", "Party size", "Default number of people to split between", 5.0, 2.0, 5.0))
    private var recorded: Container? = null

    private var pending: Double? = null
    private var pendingAt = 0L

    override fun register() {
        Resets.register("loot") { set(0.0) }
        on<GuiScreenEvent.DrawScreenEvent.Post> {
            val c = ContainerWatcher.current ?: return@on
            if (SplitMath.isTrade(c)) trade(c) else if (SplitMath.isRewardChest(c)) chest(c)
        }
        // Buying a reward chest adds its profit to the session pool.
        on<GuiScreenEvent.MouseInputEvent.Pre> { e ->
            val gui = e.gui as? GuiContainer ?: return@on
            val c = ContainerWatcher.current ?: return@on
            if (!Mouse.getEventButtonState() || !SplitMath.isRewardChest(c) || c === recorded) return@on
            val slot = gui.slotUnderMouse ?: return@on
            if (c.at(slot.slotNumber)?.name != "Open Reward Chest") return@on
            recorded = c
            val value = SplitMath.value(SplitMath.rewards(c)) { GameData.prices.value(it) }
            // The server can refuse the purchase, so wait briefly for an error before adding it.
            pending = value.coins - SplitMath.rewardCost(c)
            pendingAt = System.currentTimeMillis()
        }
        on<ChatLineEvent> { e ->
            if (!e.actionBar && pending != null && SplitMath.isRefusal(e.plain.trim())) {
                pending = null
                recorded = null
            }
        }
        on<SecondEvent> {
            val value = pending ?: return@on
            if (System.currentTimeMillis() - pendingAt >= 2_000) {
                pending = null
                add(value)
            }
        }
        Commands.register("loot", "/fpomni loot [add <ITEM_ID> [qty] | coins <n> | clear]") cmd@{ args, reply ->
            when (args.getOrNull(0)?.lowercase()) {
                "add" -> {
                    val id = args.getOrNull(1)?.uppercase() ?: return@cmd reply("Which item id?")
                    val price = GameData.prices.value(id)
                        ?: return@cmd reply("No price for $id. Set one: /fpomni price $id <coins>")
                    add(price * (args.getOrNull(2)?.toIntOrNull() ?: 1))
                }
                "coins" -> add(args.getOrNull(1)?.let { Numbers.parse(it) } ?: return@cmd reply("How many coins?"))
                "clear" -> set(0.0)
            }
            reply("Session loot: §6${Numbers.coins(pool())}")
        }
        Commands.register("split", "/fpomni split [2-5] [say]") cmd@{ args, reply ->
            val people = args.firstNotNullOfOrNull { it.toIntOrNull() }?.coerceIn(2, 5) ?: party.value.toInt()
            val total = pool().toLong()
            if (total <= 0) return@cmd reply("Nothing to split yet")
            val message = "Loot ${Numbers.coins(total.toDouble())} / $people = ${Numbers.coins(SplitMath.shares(total, people)[0].toDouble())} each"
            // Party chat only when you ask for it.
            if (args.any { it.equals("say", true) }) Minecraft.getMinecraft().thePlayer?.sendChatMessage("/pc $message")
            else reply(message)
        }
        Commands.register("price", "/fpomni price <ITEM_ID> [coins|clear]") cmd@{ args, reply ->
            val id = args.getOrNull(0)?.uppercase() ?: return@cmd reply("Which item id?")
            val value = args.getOrNull(1)
            if (value != null) GameData.prices.setManual(id, if (value == "clear") null else Numbers.parse(value))
            reply("${GameData.items.name(id)}: ${GameData.prices.value(id)?.let { Numbers.coins(it) } ?: "unknown"}")
            GameData.save()
        }
    }

    private fun pool(): Double = ProfileStore.section("loot").get("total")?.asDouble ?: 0.0

    private fun set(v: Double) {
        ProfileStore.section("loot").add("total", JsonPrimitive(v))
        ProfileStore.markDirty("loot")
        ProfileStore.flush()
    }

    private fun add(v: Double) = set(pool() + v)

    private fun trade(c: Container) {
        val mine = SplitMath.value(SplitMath.tradeSide(c, true)) { GameData.prices.value(it) }
        val theirs = SplitMath.value(SplitMath.tradeSide(c, false)) { GameData.prices.value(it) }
        val net = theirs.coins - mine.coins
        val lines = arrayListOf(
            "§bTrade value", "§7You give: §6${Numbers.coins(mine.coins)}", "§7You get: §6${Numbers.coins(theirs.coins)}",
            (if (net >= 0) "§a+" else "§c") + Numbers.coins(net)
        )
        val unknown = mine.unpriced + theirs.unpriced
        // Unpriced items make the totals unreliable, so name them.
        if (unknown.isNotEmpty()) lines.add("§cNot counted: ${unknown.take(4).joinToString()}")
        Panel.beside(lines, right = true)
    }

    private fun chest(c: Container) {
        val value = SplitMath.value(SplitMath.rewards(c)) { GameData.prices.value(it) }
        val cost = SplitMath.rewardCost(c)
        val profit = value.coins - cost
        val lines = arrayListOf(
            "§b${c.title}", "§7Value: §6${Numbers.coins(value.coins)}", "§7Cost: §c${Numbers.coins(cost)}",
            (if (profit >= 0) "§aProfit: +" else "§cLoss: ") + Numbers.coins(profit),
            "§7Per person (${party.value.toInt()}): §f${Numbers.coins(profit / party.value)}"
        )
        if (value.unpriced.isNotEmpty()) lines.add("§8Unpriced: ${value.unpriced.take(3).joinToString()}")
        Panel.beside(lines, right = true)
    }
}
