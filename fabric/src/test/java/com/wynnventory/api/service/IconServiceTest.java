package com.wynnventory.api.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.wynnventory.model.item.Icon;
import com.wynnventory.model.item.simple.SimpleItemType;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class IconServiceTest {
    private static final List<String> FILES =
            List.of("gear.json", "materials.json", "ingredients.json", "aspects.json", "tomes.json", "charms.json");

    private static final Duration TIMEOUT = Duration.ofSeconds(2);

    // The request is accepted and then never answered.
    private static final HttpHandler NEVER_ANSWERS = exchange -> {};

    // The headers and the start of the body arrive, and then nothing more.
    private static final HttpHandler STALLS_MID_BODY = exchange -> {
        exchange.sendResponseHeaders(200, 100_000);
        exchange.getResponseBody().write("{\"Divzer\":".getBytes(StandardCharsets.UTF_8));
        exchange.getResponseBody().flush();
    };

    private HttpServer server;
    private String baseUrl;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void fetchAllReturnsWithoutWaitingForAServerThatNeverAnswers() throws Exception {
        FILES.forEach(file -> server.createContext("/" + file, NEVER_ANSWERS));

        CompletableFuture<Void> loading = fetchAllWithoutBlocking();
        assertFalse(loading.isDone(), "fetchAll must return before the requests have finished");

        // The load gives up at its timeout, and lookups fall back to the default icon.
        loading.get(10, TimeUnit.SECONDS);
        assertIcon("attribute", "gear.divzer", IconService.INSTANCE.resolveIcon("Divzer", SimpleItemType.GEAR));
    }

    @Test
    void fetchAllGivesUpOnAResponseBodyThatStalls() throws Exception {
        FILES.forEach(file -> server.createContext("/" + file, STALLS_MID_BODY));

        CompletableFuture<Void> loading = fetchAllWithoutBlocking();
        assertFalse(loading.isDone(), "fetchAll must return before the requests have finished");

        loading.get(10, TimeUnit.SECONDS);
        assertIcon("attribute", "gear.divzer", IconService.INSTANCE.resolveIcon("Divzer", SimpleItemType.GEAR));
    }

    @Test
    void fetchAllLoadsTheIconsOfEveryFile() throws Exception {
        serve("gear.json", "{\"Divzer\":" + icon("attribute", "bow.thunder3") + "}");
        serve("materials.json", "{\"Oak Wood\":" + icon("attribute", "profession.wood.oak") + "}");
        serve("ingredients.json", "{\"Ocea Steel\":" + icon("attribute", "ingredient.steel") + "}");
        serve(
                "aspects.json",
                "{\"warrior\":{\"Aspect of Empowering Fantasy\":"
                        + "{\"tiers\":{},\"icon\":{\"format\":\"attribute\",\"value\":\"aspect.warrior\"}}}}");
        serve("tomes.json", "{\"Fighter's Tome of Combat Mastery I\":" + icon("attribute", "tome.weapon") + "}");
        serve("charms.json", "{\"Charm of the Stone\":" + icon("attribute", "charm.stone") + "}");

        fetchAllWithoutBlocking().get(10, TimeUnit.SECONDS);

        IconService icons = IconService.INSTANCE;
        assertIcon("attribute", "bow.thunder3", icons.resolveIcon("Divzer", SimpleItemType.GEAR));
        assertIcon("attribute", "profession.wood.oak", icons.resolveIcon("Oak Wood", SimpleItemType.MATERIAL));
        assertIcon("attribute", "ingredient.steel", icons.resolveIcon("Ocea Steel", SimpleItemType.INGREDIENT));
        assertIcon(
                "aspect_attribute",
                "aspect.warrior",
                icons.resolveIcon("Aspect of Empowering Fantasy", SimpleItemType.ASPECT));
        assertIcon(
                "attribute",
                "tome.weapon",
                icons.resolveIcon("Fighter's Tome of Combat Mastery I", SimpleItemType.TOME));
        assertIcon("attribute", "charm.stone", icons.resolveIcon("Charm of the Stone", SimpleItemType.CHARM));
    }

    @Test
    void aFileThatFailsDoesNotDiscardTheOthers() throws Exception {
        // gear.json never arrives and the unregistered files answer 404, while materials.json loads.
        server.createContext("/gear.json", NEVER_ANSWERS);
        serve("materials.json", "{\"Oak Wood\":" + icon("attribute", "profession.wood.oak") + "}");

        fetchAllWithoutBlocking().get(10, TimeUnit.SECONDS);

        IconService icons = IconService.INSTANCE;
        assertIcon("attribute", "profession.wood.oak", icons.resolveIcon("Oak Wood", SimpleItemType.MATERIAL));
        assertIcon("attribute", "gear.divzer", icons.resolveIcon("Divzer", SimpleItemType.GEAR));
    }

    // Fails instead of hanging the build if fetchAll ever waits on the network again.
    private CompletableFuture<Void> fetchAllWithoutBlocking() {
        return assertTimeoutPreemptively(Duration.ofSeconds(10), () -> IconService.INSTANCE.fetchAll(baseUrl, TIMEOUT));
    }

    private void serve(String file, String json) {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        server.createContext("/" + file, exchange -> {
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
    }

    private static String icon(String format, String value) {
        return "{\"icon\":{\"format\":\"" + format + "\",\"value\":\"" + value + "\"}}";
    }

    private static void assertIcon(String format, String value, Icon icon) {
        assertEquals(format, icon.getFormat());
        assertEquals(value, icon.getValue());
    }
}
