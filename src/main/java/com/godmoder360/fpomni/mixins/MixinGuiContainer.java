package com.godmoder360.fpomni.mixins;

import com.godmoder360.fpomni.hud.SlotHighlights;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiContainer.class)
public class MixinGuiContainer {
    // Drawn before the item, so icons and tooltips stay on top of the colour.
    @Inject(method = "drawSlot", at = @At("HEAD"))
    private void fpomni$highlight(Slot slot, CallbackInfo ci) {
        int color = SlotHighlights.colorFor(slot.slotNumber);
        if (color != 0) {
            Gui.drawRect(slot.xDisplayPosition, slot.yDisplayPosition,
                    slot.xDisplayPosition + 16, slot.yDisplayPosition + 16, color);
        }
    }
}
