package com.godmoder360.fpomni.core

import net.minecraftforge.client.event.ClientChatReceivedEvent
import net.minecraftforge.client.event.GuiOpenEvent
import net.minecraftforge.client.event.GuiScreenEvent
import net.minecraftforge.client.event.RenderGameOverlayEvent
import net.minecraftforge.client.event.RenderLivingEvent
import net.minecraftforge.client.event.RenderWorldLastEvent
import net.minecraftforge.event.entity.player.AttackEntityEvent
import net.minecraftforge.event.entity.player.PlayerInteractEvent
import net.minecraftforge.event.entity.player.ItemTooltipEvent
import net.minecraftforge.event.world.WorldEvent
import net.minecraftforge.fml.common.eventhandler.EventPriority
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent
import net.minecraftforge.fml.common.gameevent.InputEvent
import net.minecraftforge.fml.common.gameevent.TickEvent

/** The only class registered on Forge's bus; it forwards to [Bus]. */
object ForgeBridge {
    @SubscribeEvent
    fun tick(e: TickEvent.ClientTickEvent) {
        if (e.phase == TickEvent.Phase.END) Bus.post(e)
    }

    @SubscribeEvent
    fun overlay(e: RenderGameOverlayEvent.Post) {
        if (e.type == RenderGameOverlayEvent.ElementType.ALL) Bus.post(e)
    }

    // receiveCanceled: trackers still need messages another mod's chat filter hid.
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    fun chat(e: ClientChatReceivedEvent) {
        Bus.post(ChatLineEvent(Text.strip(e.message.unformattedText), e.message.formattedText, e.type.toInt() == 2))
    }

    @SubscribeEvent
    fun guiOpen(e: GuiOpenEvent) = Bus.post(e)

    @SubscribeEvent
    fun guiDraw(e: GuiScreenEvent.DrawScreenEvent.Post) = Bus.post(e)

    @SubscribeEvent
    fun guiKey(e: GuiScreenEvent.KeyboardInputEvent.Pre) = Bus.post(e)

    @SubscribeEvent
    fun guiMouse(e: GuiScreenEvent.MouseInputEvent.Pre) = Bus.post(e)

    @SubscribeEvent
    fun tooltip(e: ItemTooltipEvent) = Bus.post(e)

    @SubscribeEvent
    fun worldLoad(e: WorldEvent.Load) = Bus.post(e)

    @SubscribeEvent
    fun renderLiving(e: RenderLivingEvent.Pre<*>) = Bus.post(e)

    @SubscribeEvent
    fun renderWorld(e: RenderWorldLastEvent) = Bus.post(e)

    // Also fires on the integrated server thread, so only client-side clicks are passed on.
    @SubscribeEvent
    fun interact(e: PlayerInteractEvent) {
        if (e.world?.isRemote == true) Bus.post(e)
    }

    @SubscribeEvent
    fun attack(e: AttackEntityEvent) {
        if (e.entityPlayer?.worldObj?.isRemote == true) Bus.post(e)
    }

    @SubscribeEvent
    fun key(e: InputEvent.KeyInputEvent) = Bus.post(e)
}
