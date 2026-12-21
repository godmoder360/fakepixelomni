package com.godmoder360.fpomni.core

import com.godmoder360.fpomni.config.ConfigManager
import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.hud.HudManager
import com.godmoder360.fpomni.gui.ClickGuiScreen
import com.godmoder360.fpomni.hud.HudEditorScreen
import net.minecraft.client.Minecraft
import net.minecraft.command.CommandBase
import net.minecraft.command.ICommandSender
import net.minecraft.util.ChatComponentText

class OmniCommand : CommandBase() {
    override fun getCommandName() = "fpomni"
    override fun getCommandUsage(sender: ICommandSender) = "/fpomni [help|hud|...]"
    override fun getRequiredPermissionLevel() = 0
    override fun canCommandSenderUseCommand(sender: ICommandSender) = true

    override fun processCommand(sender: ICommandSender, args: Array<String>) {
        val mc = Minecraft.getMinecraft()
        val reply = { text: String -> sender.addChatMessage(ChatComponentText("§b[Omni] §7$text")) }
        val name = args.firstOrNull()?.lowercase()
        // Screens open one tick later: the chat screen closes after the command runs.
        if (name == null) return Scheduler.later { mc.displayGuiScreen(ClickGuiScreen()) }
        val sub = Commands.get(name)
        if (sub != null) return sub.run(args.drop(1), reply)
        reply("/fpomni - menu")
        Commands.usages().forEach { reply(it) }
    }

    companion object {
        fun registerBasics() {
            Commands.register("hud", "/fpomni hud [list | reset [id] | scale <id> <0.5-3>] - move and size HUD elements") { args, reply ->
                val find = { id: String? -> HudManager.elements.filter { id == null || it.id.equals(id, true) } }
                when (args.firstOrNull()?.lowercase()) {
                    null -> Scheduler.later { Minecraft.getMinecraft().displayGuiScreen(HudEditorScreen(null)) }
                    "list" -> HudManager.elements.forEach { reply("${it.id}: ${it.title}, size ${String.format("%.1f", it.scale)}") }
                    "reset" -> {
                        val targets = find(args.getOrNull(1))
                        targets.forEach { it.resetPosition() }
                        ConfigManager.save()
                        reply(if (targets.isEmpty()) "No HUD element called ${args.getOrNull(1)}. Try /fpomni hud list" else "Reset ${targets.size} element(s)")
                    }
                    "scale" -> {
                        val value = args.getOrNull(2)?.toFloatOrNull()
                        val target = find(args.getOrNull(1)).firstOrNull()
                        if (value == null || target == null || args.size < 3) reply("Usage: /fpomni hud scale <id> <0.5-3>")
                        else {
                            target.scale = value.coerceIn(HudManager.MIN_SCALE, HudManager.MAX_SCALE)
                            ConfigManager.save()
                            reply("${target.title} size ${String.format("%.1f", target.scale)}")
                        }
                    }
                    else -> reply("Use list, reset or scale")
                }
            }
            Commands.register("reset", "/fpomni reset <name|all> - clear a tracker") { args, reply ->
                val name = args.firstOrNull()?.lowercase()
                if (name == null || !Resets.run(name)) reply("Reset what? ${Resets.names().joinToString()}, all")
                else reply("Reset $name")
            }
            Commands.register("test", "/fpomni test - test alert") { _, _ -> Notifications.show("§aFakepixelOmni alert test") }
            Commands.register("profile", "/fpomni profile [name]") { args, reply ->
                args.firstOrNull()?.let { ProfileStore.switchTo(Minecraft.getMinecraft().session.username, it) }
                reply("Profile: ${ProfileStore.profile}")
            }
            Commands.register("debug", "/fpomni debug - what the mod detects") { _, reply ->
                reply("skyblock=${SkyBlockState.inSkyBlock} location='${SkyBlockState.location}' profile=${SkyBlockState.profile}")
                SkyBlockState.sidebar.forEach { reply("side: $it") }
                SkyBlockState.tabLines.filter { it.isNotEmpty() }.forEach { reply("tab: $it") }
                reply("footer: ${SkyBlockState.tabFooter}")
            }
        }
    }
}
