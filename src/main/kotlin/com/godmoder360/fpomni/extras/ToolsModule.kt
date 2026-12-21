package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.core.Text
import com.godmoder360.fpomni.render.WorldRender
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraft.entity.item.EntityArmorStand
import net.minecraft.nbt.NBTTagCompound
import net.minecraft.util.ChatComponentText
import net.minecraft.util.ChatStyle
import net.minecraft.event.ClickEvent
import net.minecraftforge.client.event.RenderWorldLastEvent
import java.net.URLEncoder

/** Small helpers: copy what the mod sees, search the wiki, and mark players. */
object ToolsModule : Module("tools", "Tools", Category.GENERAL, "/fpomni copy, wiki and mark commands") {
    private val marked = LinkedHashSet<String>()

    override fun register() {
        on<RenderWorldLastEvent> { e ->
            if (marked.isEmpty()) return@on
            val world = Minecraft.getMinecraft().theWorld ?: return@on
            val me = Minecraft.getMinecraft().thePlayer
            for (p in world.playerEntities) {
                if (p === me || marked.none { it.equals(p.name, true) }) continue
                WorldRender.box(p.entityBoundingBox, 0xFFFF55FF.toInt(), e.partialTicks)
                WorldRender.label("§d${p.name}", p.posX, p.posY + 2.6, p.posZ, e.partialTicks)
            }
        }
        Commands.register("mark", "/fpomni mark <player> | clear - outline a player through walls") { args, reply ->
            val name = args.firstOrNull()
            when {
                name == null -> reply(if (marked.isEmpty()) "Nobody marked" else "Marked: ${marked.joinToString()}")
                name == "clear" -> {
                    marked.clear()
                    reply("Cleared")
                }
                !marked.add(name) -> {
                    marked.remove(name)
                    reply("Unmarked $name")
                }
                else -> reply("Marked $name")
            }
        }
        Commands.register("wiki", "/fpomni wiki <text> - clickable wiki search link") { args, reply ->
            if (args.isEmpty()) return@register reply("What should I search for?")
            val url = "https://wiki.hypixel.net/index.php?search=" + URLEncoder.encode(args.joinToString(" "), "UTF-8")
            val link = ChatComponentText("§b[Omni] §n$url")
            link.setChatStyle(ChatStyle().setChatClickEvent(ClickEvent(ClickEvent.Action.OPEN_URL, url)))
            Minecraft.getMinecraft().thePlayer?.addChatMessage(link)
        }
        Commands.register("copy", "/fpomni copy sidebar|tab|held|nametags - copy to clipboard") { args, reply ->
            val mc = Minecraft.getMinecraft()
            val text: String? = when (args.firstOrNull()?.lowercase()) {
                "sidebar" -> SkyBlockState.readSidebar().joinToString("\n")
                "tab" -> (SkyBlockState.tabLines + SkyBlockState.tabFooter).joinToString("\n")
                "held" -> mc.thePlayer?.heldItem?.writeToNBT(NBTTagCompound())?.toString()
                "nametags" -> {
                    val player = mc.thePlayer
                    val area = player?.entityBoundingBox?.expand(20.0, 20.0, 20.0)
                    if (player == null || area == null) null
                    else mc.theWorld?.getEntitiesWithinAABB(EntityArmorStand::class.java, area)
                        ?.filter { it.hasCustomName() }?.joinToString("\n") { Text.strip(it.customNameTag) }
                }
                else -> return@register reply("Use sidebar, tab, held or nametags")
            }
            if (text.isNullOrEmpty()) reply("Nothing to copy")
            else {
                GuiScreen.setClipboardString(text)
                reply("Copied ${text.length} characters")
            }
        }
    }
}
