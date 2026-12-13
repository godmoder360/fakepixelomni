package com.godmoder360.fpomni.core

import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.data.GameData
import com.godmoder360.fpomni.inventory.ContainerEvent
import java.io.File

/**
 * `/fpomni record` saves what the server shows (chat, sidebar, tab list, menus) to one file, so
 * formats that differ on Fakepixel can be read from real play. Private messages are left out.
 */
object Recorder {
    private const val LIMIT = 2_000_000
    private var buffer: StringBuilder? = null
    private var file: File? = null
    private var lastSidebar: List<String> = emptyList()
    private var lastTab: List<String> = emptyList()
    private var seconds = 0

    fun isPrivate(line: String) = line.startsWith("From ") || line.startsWith("To ")

    fun register() {
        Bus.on<ChatLineEvent>("recorder") { e ->
            if (buffer != null && !isPrivate(e.plain.trim())) add("${if (e.actionBar) "BAR " else "CHAT"} ${e.formatted}")
        }
        Bus.on<ContainerEvent>("recorder") { e ->
            if (buffer == null) return@on
            val c = e.container
            add("MENU title='${c.title}' size=${c.size}")
            for (i in c.items) {
                add("  slot ${i.slot}: id=${i.id} x${i.count} '${i.name}'")
                i.lore.forEach { add("      $it") }
            }
        }
        Bus.on<SecondEvent>("recorder") {
            if (buffer == null) return@on
            val side = SkyBlockState.sidebar
            if (side != lastSidebar) {
                lastSidebar = side
                side.forEach { add("SIDE $it") }
            }
            val tab = SkyBlockState.tabLines
            if (tab != lastTab && ++seconds >= 5) {
                seconds = 0
                lastTab = tab
                tab.filter { it.isNotEmpty() }.forEach { add("TAB  $it") }
                add("FOOT ${SkyBlockState.tabFooter}")
                save()
            }
        }
        Commands.register("record", "/fpomni record - start or stop saving chat, sidebar and menus") { _, reply ->
            if (buffer == null) {
                buffer = StringBuilder()
                file = File(GameData.configDir, "dumps/record-${System.currentTimeMillis()}.txt")
                lastSidebar = emptyList()
                lastTab = emptyList()
                reply("Recording. Run /fpomni record again to stop.")
            } else {
                save()
                buffer = null
                reply("Saved ${file?.path}")
            }
        }
    }

    private fun add(line: String) {
        val b = buffer ?: return
        if (b.length < LIMIT) b.appendLine(line)
    }

    private fun save() {
        val f = file ?: return
        buffer?.let { JsonStore.write(f, it.toString()) }
    }
}
