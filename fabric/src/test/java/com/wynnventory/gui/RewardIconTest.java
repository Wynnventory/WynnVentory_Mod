package com.wynnventory.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.wynntils.models.gear.type.GearTier;
import com.wynnventory.model.item.Icon;
import com.wynnventory.model.item.simple.SimpleItem;
import com.wynnventory.model.item.simple.SimpleItemType;
import org.junit.jupiter.api.Test;

public class RewardIconTest {
    private static SimpleItem reward(SimpleItemType type, String iconValue) {
        Icon icon = iconValue == null ? null : new Icon("attribute", iconValue);
        return new SimpleItem("Reward", GearTier.NORMAL, type, "", icon);
    }

    @Test
    void usesTheIconTheApiNames() {
        assertEquals(RewardIcon.HEARTY_KIBBLE, RewardIcon.of(reward(SimpleItemType.MOUNT_FOOD, "mount.heartyKibble")));
        assertEquals(
                RewardIcon.INGREDIENT_BAG_STUFFED,
                RewardIcon.of(reward(SimpleItemType.INGREDIENT_BAG, "pouch.crafterStuffed")));
    }

    @Test
    void aMissingOrNewIconFallsBackToTheTypesDefault() {
        assertEquals(RewardIcon.INGREDIENT_BAG_VARIED, RewardIcon.of(reward(SimpleItemType.INGREDIENT_BAG, null)));
        assertEquals(RewardIcon.GOLDEN_BLEND, RewardIcon.of(reward(SimpleItemType.MOUNT_FOOD, "mount.newFood")));
        assertEquals(RewardIcon.ABILITY_SHARD, RewardIcon.of(reward(SimpleItemType.ABILITY_SHARD, null)));
        assertEquals(RewardIcon.TRINKET, RewardIcon.of(reward(SimpleItemType.TRINKET, null)));
    }

    @Test
    void typesWithAGuideItemHaveNoRewardIcon() {
        assertNull(RewardIcon.of(reward(SimpleItemType.GEAR, "gear.divzer")));
        assertNull(RewardIcon.of(reward(null, null)));
    }

    @Test
    void everyIconHasItsTexture() {
        for (RewardIcon icon : RewardIcon.values()) {
            String path = "/assets/wynnventory/" + icon.resource().getPath();
            assertNotNull(RewardIcon.class.getResource(path), path);
        }
    }
}
