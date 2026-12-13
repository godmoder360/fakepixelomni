package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.config.Keybind
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.Scheduler
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.gui.ListScreen
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.inventory.GuiContainer
import net.minecraftforge.client.event.GuiScreenEvent
import org.lwjgl.input.Keyboard

object CraftingModule : Module("crafting_tree", "Crafting Tree", Category.INVENTORY, "Ctrl+R on an item: full recipe tree and what you lack") {
    private val key = setting(Keybind("key", "Key (with Ctrl)", "Pressed together with Ctrl while hovering an item", Keyboard.KEY_R))

    override fun register() {
        on<GuiScreenEvent.KeyboardInputEvent.Pre> { e ->
            val gui = e.gui as? GuiContainer ?: return@on
            if (!Keyboard.getEventKeyState() || Keyboard.getEventKey() != key.value || !GuiScreen.isCtrlKeyDown()) return@on
            val stack = gui.slotUnderMouse?.stack ?: return@on
            e.isCanceled = true
            open(ItemReader.id(stack), gui)
        }
        Commands.register("craft", "/fpomni craft <item id or name>") { args, reply ->
            val text = args.joinToString(" ")
            val id = if (GameData.items[text.uppercase()] != null) text.uppercase() else GameData.items.idByName(text)
            if (id == null) reply("Unknown item '$text'") else Scheduler.later { open(id, null) }
        }
    }

    private fun open(id: String, parent: GuiScreen?) {
        when {
            !GameData.items.ready -> Notifications.show("Item data is still loading", 2, null)
            GameData.items[id] == null -> Notifications.show("No data for this item", 2, null)
            else -> Minecraft.getMinecraft().displayGuiScreen(TreeScreen(id, parent))
        }
    }

    private class TreeScreen(private val id: String, parent: GuiScreen?) : ListScreen(parent) {
        private var quantity = 1L
        private var useStock = true
        private val collapsed = HashSet<String>()
        private val tree = CraftingTree(GameData.items)

        override fun heading() = "${GameData.items.name(id)} x$quantity"
        override fun hint() = "+/-: amount (Shift x10) | S: ${if (useStock) "using" else "ignoring"} storage | Click: fold"

        override fun key(keyCode: Int, typed: Char) {
            val step = if (isShiftKeyDown()) 10L else 1L
            when {
                typed == '+' || typed == '=' -> quantity += step
                typed == '-' || typed == '_' -> quantity = (quantity - step).coerceAtLeast(1)
                keyCode == Keyboard.KEY_S -> useStock = !useStock
            }
        }

        override fun rows(): List<Row> {
            val stock = if (useStock) StorageCache.totals(StorageModule.data()) else emptyMap()
            val plan = tree.plan(id, quantity, stock)
            val rows = ArrayList<Row>()

            fun add(n: CraftingTree.Node, depth: Int, path: String) {
                val here = "$path/${n.id}"
                val have = if (n.owned > 0) " §a(have ${n.owned})" else ""
                val color = if (n.owned >= n.needed) "§a" else "§f"
                val fold = if (n.children.isEmpty()) "" else if (here in collapsed) "§7[+] " else "§7[-] "
                val click = if (n.children.isEmpty()) null else ({ if (!collapsed.remove(here)) collapsed.add(here); Unit })
                rows.add(Row("$fold$color${n.needed}x ${GameData.items.name(n.id)}$have", depth, click))
                if (here !in collapsed) n.children.forEach { add(it, depth + 1, here) }
            }
            add(plan.root, 0, "")

            rows.add(Row(""))
            rows.add(Row(if (plan.missing.isEmpty()) "§aYou have everything" else "§eStill needed:"))
            var cost = 0.0
            var unpriced = 0
            for ((item, n) in plan.missing.entries.sortedByDescending { it.value }) {
                val price = GameData.prices.value(item)
                if (price == null) unpriced++ else cost += price * n
                val label = price?.let { " §7~${Numbers.coins(it * n)}" } ?: ""
                rows.add(Row("§c${n}x §f${GameData.items.name(item)}$label", 1))
            }
            if (cost > 0) rows.add(Row("§7Known cost: §6${Numbers.coins(cost)}" + if (unpriced > 0) " §7(+$unpriced unpriced)" else ""))
            return rows
        }
    }
}
