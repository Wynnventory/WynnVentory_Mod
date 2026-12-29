package com.wynnventory.model.reward;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

public class RewardPoolTest {
    @Test
    void everyLootrunCampOfTheApiIsKnown() {
        // The region names WynnVentory_Web gives the official camps (CAMP_REGIONS in wynncraft_pool_converter.py)
        List<String> camps = List.of(
                "Canyon of the Lost",
                "Canyon of the Lost (North)",
                "Corkus",
                "Molten Heights",
                "Sky Islands",
                "Silent Expanse",
                "Fruma Foray (West)",
                "Fruma Foray (East)");

        for (String camp : camps) {
            RewardPool pool = RewardPool.fromFullName(camp);
            assertEquals(camp, pool == null ? null : pool.getFullName());
            assertEquals(RewardType.LOOTRUN, pool.getType());
        }
    }

    @Test
    void aPoolWithoutAKnownScreenTitleDoesNotBreakTheTitleLookup() {
        assertNull(RewardPool.fromTitle("Some other screen"));
        assertEquals(RewardPool.CORKUS, RewardPool.fromTitle("\uDAFF\uDFF2\uE00A\uDAFF\uDF6F\uF007"));
        assertEquals(RewardPool.WARTORN_PALACE, RewardPool.fromTitle("\uDAFF\uDFEA\uE00D\uDAFF\uDF6F\uF04B"));
    }
}
