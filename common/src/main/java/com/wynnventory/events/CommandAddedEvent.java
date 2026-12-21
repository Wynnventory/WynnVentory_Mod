package com.wynnventory.events;

import com.mojang.brigadier.tree.RootCommandNode;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.neoforged.bus.api.Event;

public class CommandAddedEvent extends Event {
    private final RootCommandNode<SuggestionContext> root;

    public CommandAddedEvent(RootCommandNode<SuggestionContext> root) {
        this.root = root;
    }

    public RootCommandNode<SuggestionContext> getRoot() {
        return root;
    }
}
