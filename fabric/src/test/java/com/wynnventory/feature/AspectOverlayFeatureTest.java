package com.wynnventory.feature;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wynnventory.events.RaidLobbyScreenInitEvent;
import com.wynnventory.gui.widget.WynnventoryButton;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

public class AspectOverlayFeatureTest {
    @Test
    void openingTheLobbyDoesNotWaitForPoolsThatAreStillLoading() {
        AspectOverlayFeature feature = new AspectOverlayFeature();
        List<WynnventoryButton> added = new ArrayList<>();
        RaidLobbyScreenInitEvent event = new RaidLobbyScreenInitEvent(added::add, 0, 0, 176);

        // Fails instead of hanging the build if the lobby ever waits on the pools again.
        assertTimeoutPreemptively(
                Duration.ofSeconds(5), () -> feature.addOverlayWhenLoaded(event, new CompletableFuture<>()));

        assertTrue(added.isEmpty(), "nothing can be added before the pools have arrived");
    }
}
