package com.wynnventory.feature.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.wynnventory.core.WynnventoryMod;
import com.wynnventory.core.config.ModConfig;
import com.wynnventory.gui.screen.RewardScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public enum Keybinds {
    OPEN_REWARD_POOL("key.wynnventory.openRewardScreen", InputConstants.KEY_N, false, RewardScreen::open),
    SETTINGS_TOGGLE_TOOLTIPS(
            "key.wynnventory.toggleTooltips", InputConstants.UNKNOWN.getValue(), true, ModConfig::toggleTooltips),
    SETTINGS_TOGGLE_BOXED_TOOLTIPS(
            "key.wynnventory.toggleBoxedTooltips",
            InputConstants.UNKNOWN.getValue(),
            true,
            ModConfig::toggleBoxedTooltips);

    public static final KeyMapping.Category ROOT_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(WynnventoryMod.MOD_ID, "root"));

    public final String translationKey;
    public final int defaultKey;
    public final boolean allowInInventory;
    public final Runnable callback;

    Keybinds(String translationKey, int defaultKey, boolean allowInInventory, Runnable callback) {
        this.translationKey = translationKey;
        this.defaultKey = defaultKey;
        this.allowInInventory = allowInInventory;
        this.callback = callback;
    }
}
