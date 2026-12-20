package com.wynnventory.api.service;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.wynnventory.core.WynnventoryMod;
import com.wynnventory.model.item.Icon;
import com.wynnventory.model.item.simple.SimpleItemType;
import com.wynnventory.util.StringUtils;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public enum IconService {
    INSTANCE;

    private static final String REFERENCE_URL =
            "https://raw.githubusercontent.com/Wynntils/Static-Storage/main/Reference/";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    // Generous on purpose: the files add up to several MB, and nothing waits for the download.
    private static final Duration FETCH_TIMEOUT = Duration.ofMinutes(2);

    private static final HttpClient CLIENT =
            HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    private static final Gson GSON = new Gson();

    // Replaced as a whole once loading finishes, so lookups from other threads never see a partial map.
    private volatile Map<String, JsonObject> allEntries = Map.of();

    IconService() {}

    /**
     * Loads the icon data in the background and returns right away, so a slow or unreachable host cannot hold up
     * the caller. Until the returned future completes, {@link #resolveIcon} answers with the fallback icon.
     */
    public CompletableFuture<Void> fetchAll() {
        return fetchAll(REFERENCE_URL, FETCH_TIMEOUT);
    }

    // Visible for testing.
    CompletableFuture<Void> fetchAll(String baseUrl, Duration timeout) {
        CompletableFuture<Map<String, JsonObject>> gear = fetchJson(baseUrl + "gear.json", timeout);
        CompletableFuture<Map<String, JsonObject>> materials = fetchJson(baseUrl + "materials.json", timeout);
        CompletableFuture<Map<String, JsonObject>> ingredients = fetchJson(baseUrl + "ingredients.json", timeout);
        CompletableFuture<Map<String, JsonObject>> aspects = fetchJson(baseUrl + "aspects.json", timeout);
        CompletableFuture<Map<String, JsonObject>> tomes = fetchJson(baseUrl + "tomes.json", timeout);
        CompletableFuture<Map<String, JsonObject>> charms = fetchJson(baseUrl + "charms.json", timeout);

        return CompletableFuture.allOf(gear, materials, ingredients, aspects, tomes, charms)
                .thenRun(() -> {
                    Map<String, JsonObject> entries = new HashMap<>();
                    entries.putAll(gear.join());
                    entries.putAll(materials.join());
                    entries.putAll(ingredients.join());
                    entries.putAll(flattenAspects(aspects.join()));
                    entries.putAll(tomes.join());
                    entries.putAll(charms.join());

                    allEntries = entries;
                    WynnventoryMod.logInfo("Loaded {} icon entries", entries.size());
                });
    }

    public Icon resolveIcon(String lookupName, SimpleItemType itemType) {
        return resolveIcon(lookupName, itemType, defaultIconKey(lookupName));
    }

    public Icon resolveIcon(String lookupName, SimpleItemType itemType, String iconKey) {
        Icon icon = lookupFromJson(lookupName);
        if (icon != null) return icon;
        return new Icon("attribute", itemType.getIconPrefix() + "." + iconKey);
    }

    private Icon lookupFromJson(String name) {
        JsonObject entry = allEntries.get(name.replaceFirst("^Shiny ", ""));
        if (entry == null) {
            WynnventoryMod.logDebug("No JSON entry for key: " + name);
            return null;
        }

        return extractIcon(entry);
    }

    public static String defaultIconKey(String name) {
        String raw = StringUtils.toCamelCase(name).replaceAll("[^a-zA-Z0-9]", "");
        return raw.isEmpty() ? raw : Character.toLowerCase(raw.charAt(0)) + raw.substring(1);
    }

    // Never fails: a file that cannot be loaded is logged and contributes no entries.
    private CompletableFuture<Map<String, JsonObject>> fetchJson(String url, Duration timeout) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        CompletableFuture<HttpResponse<String>> response =
                CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString());

        // A request timeout (HttpRequest.Builder#timeout) only runs until the response headers arrive, so a body
        // that stalls would never finish. This deadline covers the whole exchange, and cancelling the response
        // closes a connection that is still open at that point.
        return response.thenApply(this::parseResponse)
                .orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS)
                .whenComplete((entries, error) -> response.cancel(true))
                .exceptionally(e -> {
                    WynnventoryMod.logError("Could not fetch JSON from " + url, e);
                    return Map.of();
                });
    }

    private Map<String, JsonObject> parseResponse(HttpResponse<String> response) {
        if (response.statusCode() != 200) {
            throw new IllegalStateException("Unexpected response code: " + response.statusCode());
        }

        return parseAndStripUnicodeKeys(response.body());
    }

    private Icon extractIcon(JsonObject entry) {
        if (!entry.has("icon")) {
            WynnventoryMod.logError("Missing icon for entry: " + entry);
            return null;
        }

        JsonObject iconObj = entry.getAsJsonObject("icon");

        String format = iconObj.get("format").getAsString();
        if (entry.has("tiers")) {
            format = "aspect_attribute";
        }
        JsonElement valElem = iconObj.get("value");

        String value = valElem.isJsonPrimitive()
                ? valElem.getAsString()
                : valElem.getAsJsonObject().get("name").getAsString();

        return new Icon(format, value.replace(":", "_"));
    }

    private Map<String, JsonObject> flattenAspects(Map<String, JsonObject> aspectsMap) {
        Map<String, JsonObject> flattenedMap = new HashMap<>();
        for (Map.Entry<String, JsonObject> classEntry : aspectsMap.entrySet()) {
            JsonObject classAspects = classEntry.getValue();
            // skip empty or non‐object values
            if (classAspects == null) continue;

            for (Map.Entry<String, JsonElement> aspectEntry : classAspects.entrySet()) {
                JsonElement val = aspectEntry.getValue();
                if (val != null && val.isJsonObject()) {
                    flattenedMap.put(aspectEntry.getKey(), val.getAsJsonObject());
                }
            }
        }

        return flattenedMap;
    }

    private Map<String, JsonObject> parseAndStripUnicodeKeys(String jsonBody) {
        Type mapType = new TypeToken<Map<String, JsonObject>>() {}.getType();
        Map<String, JsonObject> original = GSON.fromJson(jsonBody, mapType);

        Map<String, JsonObject> cleaned = new HashMap<>();
        for (Map.Entry<String, JsonObject> entry : original.entrySet()) {
            String strippedKey = StringUtils.removeNonAsciiChars(entry.getKey());

            if (cleaned.containsKey(strippedKey)) {
                WynnventoryMod.logWarn("Key collision after stripping Unicode: " + strippedKey);
                continue;
            }

            cleaned.put(strippedKey, entry.getValue());
        }

        return cleaned;
    }
}
