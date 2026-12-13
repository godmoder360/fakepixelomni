package com.godmoder360.fpomni.core

import com.godmoder360.fpomni.config.ProfileStore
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
            Commands.register("hud", "/fpomni hud - move HUD elements") { _, _ ->
                Scheduler.later { Minecraft.getMinecraft().displayGuiScreen(HudEditorScreen(null)) }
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
