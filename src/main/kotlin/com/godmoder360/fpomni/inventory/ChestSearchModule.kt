package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.config.ColorSetting
import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.ProfileChangedEvent
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.render.WorldRender
import net.minecraft.block.BlockChest
import net.minecraft.client.Minecraft
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.BlockPos
import net.minecraft.util.EnumFacing
import net.minecraftforge.client.event.RenderWorldLastEvent
import net.minecraftforge.event.entity.player.PlayerInteractEvent
import net.minecraftforge.event.world.WorldEvent
import net.minecraftforge.fml.common.gameevent.TickEvent

/** Remembers what is in the chests on your island and outlines the ones matching a search. */
object ChestSearchModule : Module(
    "chestsearch", "Island Chest Search", Category.INVENTORY,
    "Marks island chests holding what you type in Aetheria's search bar"
) {
    private val color = setting(ColorSetting("color", "Highlight colour", "Colour of the chest outline", 0xFF33FF66.toInt()))
    private val labels = setting(Toggle("labels", "Show counts", "Write the number of matching items above the chest", true))
    private val anywhere = setting(Toggle("anywhere", "Treat every area as my island", "Use if island detection fails on this server", false))

    private const val RECENT_CLICK_MS = 3_000L
    private const val SECTION = "island_chests"

    private var clicked: BlockXYZ? = null
    private var clickedAt = 0L
    private var openedFor: BlockXYZ? = null
    private var openedAt = 0L

    private var manualQuery = ""
    private var barQuery = ""
    private var hits: List<Pair<ChestRecord, Int>> = emptyList()
    private var ticks = 0

    private val query get() = manualQuery.ifEmpty { barQuery }

    fun onIsland(): Boolean = anywhere.value || (SkyBlockState.inSkyBlock && isIsland(SkyBlockState.location, SkyBlockState.tabLines))

    fun isIsland(location: String, tab: List<String>): Boolean =
        location.startsWith("Your Island") || location.startsWith("Private Island") ||
            tab.any { it == "Area: Private Island" }

    private fun data() = ProfileStore.section(SECTION)

    override fun register() {
        on<PlayerInteractEvent> { e ->
            if (e.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return@on
            if (e.entityPlayer !== Minecraft.getMinecraft().thePlayer) return@on
            val pos = e.pos ?: return@on
            if (e.world.getBlockState(pos).block is BlockChest) {
                clicked = BlockXYZ(pos.x, pos.y, pos.z)
                clickedAt = System.currentTimeMillis()
            } else clicked = null
        }
        on<ContainerEvent> { opened(it.container.title, it.container.items, false) }
        on<ContainerClosedEvent> { opened(it.container.title, it.container.items, true) }
        on<TickEvent.ClientTickEvent> {
            if (Minecraft.getMinecraft().currentScreen == null && openedFor != null) openedFor = null
            if (++ticks >= 5) {
                ticks = 0
                refresh()
            }
        }
        on<SecondEvent> { prune() }
        on<ProfileChangedEvent> { reset() }
        on<WorldEvent.Load> { reset() }
        on<RenderWorldLastEvent> { render(it.partialTicks) }

        Commands.register("find", "/fpomni find <text>|clear - mark island chests holding an item") { args, reply ->
            val text = args.joinToString(" ").trim()
            if (text.isEmpty() || text.equals("clear", true)) {
                manualQuery = ""
                barQuery = ""
                hits = emptyList()
                reply("Chest search cleared")
            } else {
                manualQuery = text
                search()
                reply(if (!onIsland()) "Will mark chests when you are on your island" else
                    "${hits.size} chest(s), ${hits.sumOf { it.second }} item(s) match '$text'")
            }
        }
        Commands.register("chests", "/fpomni chests [forget] - remembered island chests") { args, reply ->
            if (args.firstOrNull() == "forget") {
                data().entrySet().map { it.key }.forEach { data().remove(it) }
                save()
                hits = emptyList()
                reply("Forgot all chests on this profile")
            } else {
                reply("${ChestIndex.all(data()).size} chest(s) remembered; island=${onIsland()} " +
                    "aetheriaSearch=${AetheriaSearch.present}")
            }
        }
    }

    private fun reset() {
        clicked = null
        openedFor = null
        hits = emptyList()
    }

    private fun opened(title: String, items: List<com.godmoder360.fpomni.data.SlotItem>, closing: Boolean) {
        // Any title counts, since it must follow a click on a chest block, except storage menus.
        if (title.startsWith("Ender Chest") || title.contains("Backpack") || title.startsWith("Storage")) return
        if (!onIsland()) return
        val now = System.currentTimeMillis()
        if (openedFor == null) {
            val pos = clicked ?: return
            if (now - clickedAt > RECENT_CLICK_MS) return
            openedFor = pos
            openedAt = now
            clicked = null
        }
        val pos = openedFor ?: return
        // The server sends contents just after opening; an early empty read means nothing yet.
        if (items.isEmpty() && now - openedAt < 750) return
        if (ChestIndex.put(data(), ChestIndex.record(pos, neighbour(pos), items))) {
            save()
            search()
        }
        if (closing) openedFor = null
    }

    private fun neighbour(pos: BlockXYZ): BlockXYZ? {
        val world = Minecraft.getMinecraft().theWorld ?: return null
        val here = BlockPos(pos.x, pos.y, pos.z)
        val block = world.getBlockState(here).block
        for (side in listOf(EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.EAST, EnumFacing.WEST)) {
            val next = here.offset(side)
            if (world.getBlockState(next).block === block) return BlockXYZ(next.x, next.y, next.z)
        }
        return null
    }

    private fun save() {
        ProfileStore.markDirty(SECTION)
        ProfileStore.flush()
    }

    private fun refresh() {
        val typed = AetheriaSearch.text()
        // With a screen open the bar is authoritative. With none, keep the last search, because
        // Aetheria can be set to clear its bar when the inventory closes.
        if (typed != null && (Minecraft.getMinecraft().currentScreen != null || typed.isNotEmpty())) barQuery = typed.trim()
        search()
    }

    private fun search() {
        hits = if (query.isEmpty() || !onIsland()) emptyList() else
            ChestIndex.all(data()).map { it to it.matches(query) }.filter { it.second > 0 }
    }

    /** Drops chests that have been broken or moved. */
    private fun prune() {
        if (!onIsland()) return
        val world = Minecraft.getMinecraft().theWorld ?: return
        var changed = false
        for (chest in ChestIndex.all(data())) {
            val pos = BlockPos(chest.pos.x, chest.pos.y, chest.pos.z)
            if (world.isBlockLoaded(pos) && world.getBlockState(pos).block !is BlockChest) {
                changed = ChestIndex.remove(data(), chest.pos) || changed
            }
        }
        if (changed) save()
    }

    private fun render(partial: Float) {
        for ((chest, count) in hits) {
            val a = chest.pos
            val b = chest.other ?: a
            val box = AxisAlignedBB(
                minOf(a.x, b.x).toDouble(), a.y.toDouble(), minOf(a.z, b.z).toDouble(),
                maxOf(a.x, b.x) + 1.0, a.y + 1.0, maxOf(a.z, b.z) + 1.0
            )
            WorldRender.box(box, color.value, partial)
            if (labels.value) {
                WorldRender.label("§a$count", (box.minX + box.maxX) / 2, box.maxY + 0.45, (box.minZ + box.maxZ) / 2, partial)
            }
        }
    }
}
