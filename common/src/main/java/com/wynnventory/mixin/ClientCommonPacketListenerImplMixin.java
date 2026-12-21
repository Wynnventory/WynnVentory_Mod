package com.wynnventory.mixin;

import com.mojang.brigadier.tree.RootCommandNode;
import com.wynntils.utils.mc.McUtils;
import com.wynnventory.core.WynnventoryMod;
import com.wynnventory.events.CommandAddedEvent;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerImplMixin {
    @Inject(
            method = "handleCommands(Lnet/minecraft/network/protocol/game/ClientboundCommandsPacket;)V",
            at = @At("RETURN"))
    private void handleCommands(ClientboundCommandsPacket packet, CallbackInfo ci) {
        if (!McUtils.mc().isSameThread()) return;
        if (!((Object) this instanceof ClientPacketListener listener)) return;

        RootCommandNode<SuggestionContext> root = ((CommandBoxAccessor) listener.commandSuggestions())
                .getDispatcher()
                .getRoot();

        WynnventoryMod.postEvent(new CommandAddedEvent(root));
    }
}
