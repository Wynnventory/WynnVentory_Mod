package com.wynnventory.mixin;

import com.wynnventory.core.WynnventoryMod;
import com.wynnventory.events.InventoryKeyPressEvent;
import com.wynnventory.events.RaidLobbyScreenInitEvent;
import com.wynnventory.events.TrademarketTooltipRenderedEvent;
import com.wynnventory.model.container.Container;
import com.wynnventory.model.container.RaidLobbyContainer;
import com.wynnventory.model.container.TrademarketContainer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin extends Screen {
    @Shadow
    protected int leftPos;

    @Shadow
    protected int topPos;

    @Shadow
    protected int imageWidth;

    protected AbstractContainerScreenMixin(Component component) {
        super(component);
    }

    @Shadow
    protected abstract SlotWidget getHoveredSlot();

    @Inject(method = "extractContents(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("RETURN"))
    private void extractContents(GuiGraphicsExtractor guiGraphics, CallbackInfo ci) {
        SlotWidget hoveredSlot = getHoveredSlot();
        if (hoveredSlot == null || hoveredSlot.slot().getItem().isEmpty()) return;

        Container container = Container.current();
        if (container == null) return;

        if (TrademarketContainer.matchesTitle(container.title()))
            WynnventoryMod.postEvent(new TrademarketTooltipRenderedEvent(hoveredSlot.slot()));
    }

    @Inject(method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z", at = @At("HEAD"), cancellable = true)
    private void keyPressed(KeyEvent keyEvent, CallbackInfoReturnable<Boolean> cir) {
        InventoryKeyPressEvent event = new InventoryKeyPressEvent(keyEvent);
        WynnventoryMod.postEvent(event);

        if (event.isCanceled()) cir.cancel();
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void init(CallbackInfo ci) {
        if (RaidLobbyContainer.matchesTitle(this.getTitle().getString())) {
            WynnventoryMod.postEvent(new RaidLobbyScreenInitEvent(
                    this::addRenderableWidget, this.leftPos, this.topPos, this.imageWidth));
        }
    }
}
