package com.godmoder360.fpomni.mining

import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.ProfileChangedEvent
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.hud.HudElement
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.hud.Render
import com.godmoder360.fpomni.inventory.ItemReader
import net.minecraft.client.Minecraft

object NucleusModule : Module("nucleus", "Nucleus Checklist", Category.MINING, "Crystals found and placed, and the parts you still need") {
    private val parts = setting(Toggle("parts", "List missing parts", "Show items still needed for each crystal", true))
    private val nucleus = Nucleus()
    private var inventory: List<String> = emptyList()

    private fun inHollows() = SkyBlockState.tabLines.any { it == "Area: Crystal Hollows" } ||
        SkyBlockState.sidebar.any { it.contains("Crystal Hollows") || it.contains("Nucleus") }

    override fun register() {
        on<ChatLineEvent> { if (!it.actionBar) nucleus.chat(it.plain) }
        on<ProfileChangedEvent> { nucleus.reset() }
        on<SecondEvent> {
            if (!inHollows()) return@on
            SkyBlockState.tabLines.forEach { nucleus.tab(it) }
            val player = Minecraft.getMinecraft().thePlayer ?: return@on
            inventory = player.inventory.mainInventory.filterNotNull()
                .flatMap { listOf(Text.strip(it.displayName), ItemReader.id(it)) }
        }
        HudManager.add(object : HudElement("nucleus", "Nucleus", 0.01f, 0.55f) {
            private fun lines(): List<String> {
                val out = arrayListOf("§5Crystal Nucleus")
                for (crystal in Nucleus.CRYSTALS) {
                    val state = nucleus.get(crystal)
                    out.add("§7$crystal: ${state.label}")
                    if (parts.value && state == Nucleus.State.MISSING) {
                        val missing = Nucleus.missingItems(crystal, inventory)
                        if (missing.isNotEmpty()) out.add("§8 need ${missing.joinToString { it.removePrefix("Scavenged ") }}")
                    }
                }
                return out
            }

            override fun enabled() = this@NucleusModule.enabled.value
            override fun visible() = SkyBlockState.inSkyBlock && inHollows()
            override fun width(editing: Boolean) = lines().maxOf { Render.width(it) }
            override fun height(editing: Boolean) = 10 * lines().size

            override fun draw(editing: Boolean) {
                lines().forEachIndexed { i, s -> Render.text(s, 0, i * 10) }
            }
        })
    }
}
