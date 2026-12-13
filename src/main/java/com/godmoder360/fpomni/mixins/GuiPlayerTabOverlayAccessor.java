package com.godmoder360.fpomni.mixins;

import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read access to the tab list header/footer (blessings, buffs and profile info live there). */
@Mixin(GuiPlayerTabOverlay.class)
public interface GuiPlayerTabOverlayAccessor {
    @Accessor("header")
    IChatComponent fpomni$getHeader();

    @Accessor("footer")
    IChatComponent fpomni$getFooter();
}
