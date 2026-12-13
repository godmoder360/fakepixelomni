package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.core.Bus
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.data.Container
import com.godmoder360.fpomni.data.GameData
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.inventory.GuiChest
import net.minecraft.inventory.ContainerChest
import net.minecraftforge.client.event.GuiOpenEvent
import net.minecraftforge.fml.common.gameevent.TickEvent
import java.io.File

/** Raised when a chest GUI opens or its contents change. */
class ContainerEvent(val container: Container)

/** Raised just before a chest GUI closes, with its final contents. */
class ContainerClosedEvent(val container: Container)

/** Reads chest GUIs a few times a second, since the server fills them after opening. */
object ContainerWatcher {
    /** The open chest, or null when none is open. */
    var current: Container? = null
        private set
    private var last: Container? = null
    private var ticks = 0

    private fun read(chest: ContainerChest): Container {
        val size = chest.lowerChestInventory.sizeInventory
        val items = (0 until size).mapNotNull { i -> chest.getSlot(i).stack?.let { ItemReader.read(i, it) } }
        return Container(chest.lowerChestInventory.displayName.unformattedText.replace(Regex("§."), "").trimEnd(), size, items)
    }

    fun register() {
        Bus.on<TickEvent.ClientTickEvent>("container-watcher") {
            val screen = Minecraft.getMinecraft().currentScreen as? GuiChest
            val chest = screen?.inventorySlots as? ContainerChest
            if (chest == null) {
                current = null
                return@on
            }
            // Read at once on open, then every 5 ticks.
            if (current != null && ++ticks < 5) return@on
            ticks = 0
            val now = read(chest)
            if (now != current) {
                current = now
                last = now
                Bus.post(ContainerEvent(now))
            }
        }

        // One last read before a chest GUI goes away, so late changes are not lost.
        Bus.on<GuiOpenEvent>("container-watcher") {
            val chest = (Minecraft.getMinecraft().currentScreen as? GuiChest)?.inventorySlots as? ContainerChest
            if (chest != null) Bus.post(ContainerClosedEvent(read(chest)))
        }

        // For fixing screen formats that differ on Fakepixel.
        Commands.register("dumpgui", "/fpomni dumpgui - save the last chest GUI to a file") cmd@{ _, reply ->
            val c = last ?: return@cmd reply("Open a chest menu first")
            val text = buildString {
                appendLine("title='${c.title}' size=${c.size}")
                for (i in c.items) {
                    appendLine("slot ${i.slot}: id=${i.id} x${i.count} name='${i.name}'")
                    i.lore.forEach { appendLine("    $it") }
                }
            }
            val file = File(GameData.configDir, "dumps/gui-${System.currentTimeMillis()}.txt")
            JsonStore.write(file, text)
            reply("Saved ${file.path}")
        }
    }
}
