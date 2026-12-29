package com.wynnventory.gui;

import com.wynnventory.model.item.simple.SimpleItem;
import java.util.Locale;
import net.minecraft.resources.Identifier;

/** Textures for rewards that have no Wynntils guide item, named by the icon value the API sends. */
public enum RewardIcon {
    ABILITY_SHARD("misc.abilityShard"),
    TRINKET("misc.trinket"),
    INGREDIENT_BAG_VARIED("pouch.crafterVaried"),
    INGREDIENT_BAG_PACKED("pouch.crafterPacked"),
    INGREDIENT_BAG_STUFFED("pouch.crafterStuffed"),
    GOLDEN_BLEND("mount.goldenBlend"),
    HEARTY_KIBBLE("mount.heartyKibble"),
    INSTANT_MASH("mount.instantMash"),
    NOSWEAT_NUGGETS("mount.nosweatNuggets"),
    PROTEIN_RICH_PELLETS("mount.proteinRichPellets"),
    SUGARCRUNCH_KIBBLE("mount.sugarcrunchKibble"),
    TRAIL_MIX("mount.trailMix");

    public static final int SIZE = 16;

    private final String apiValue;
    private final Identifier resource;

    RewardIcon(String apiValue) {
        this.apiValue = apiValue;
        this.resource = Identifier.fromNamespaceAndPath(
                "wynnventory", "textures/gui/rewards/" + apiValue.toLowerCase(Locale.ROOT) + ".png");
    }

    public Identifier resource() {
        return resource;
    }

    /**
     * The icon of a reward, or null when its type is drawn from a Wynntils guide item instead. A reward with
     * a missing or new icon gets the default one of its type, so it still shows up.
     */
    public static RewardIcon of(SimpleItem item) {
        if (item.getItemTypeEnum() == null) return null;

        RewardIcon fallback = switch (item.getItemTypeEnum()) {
            case ABILITY_SHARD -> ABILITY_SHARD;
            case TRINKET -> TRINKET;
            case INGREDIENT_BAG -> INGREDIENT_BAG_VARIED;
            case MOUNT_FOOD -> GOLDEN_BLEND;
            default -> null;
        };
        if (fallback == null || item.getIcon() == null) return fallback;

        for (RewardIcon icon : values()) {
            if (icon.apiValue.equals(item.getIcon().getValue())) return icon;
        }

        return fallback;
    }
}
