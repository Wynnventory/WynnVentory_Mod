package com.wynnventory.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wynnventory.api.ApiConfig;
import com.wynnventory.api.Endpoint;
import java.net.URI;
import java.net.http.HttpRequest;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

public class HttpUtilsTest {
    private static final URI MODRINTH = URI.create("https://api.modrinth.com/v2/version_file/abc/update");

    @Test
    void aPostToAThirdPartyCarriesNoWynnventoryKey() {
        HttpRequest request = HttpUtils.buildPostRequest(MODRINTH, List.of());

        assertFalse(request.headers().firstValue("Authorization").isPresent());
        assertEquals(Optional.of("application/json"), request.headers().firstValue("Content-Type"));
        assertEquals("POST", request.method());
    }

    @Test
    void onlyTheWynnventoryApiMayReceiveTheKey() {
        assertTrue(ApiConfig.isWynnventoryApi(Endpoint.TRADE_MARKET_ITEMS.uri()));
        assertTrue(ApiConfig.isWynnventoryApi(Endpoint.LOOTPOOL_CURRENT.uri()));

        assertFalse(ApiConfig.isWynnventoryApi(MODRINTH));
        assertFalse(ApiConfig.isWynnventoryApi(Endpoint.PRICE_PREDICTION.uri()));
        assertFalse(ApiConfig.isWynnventoryApi(URI.create("http://www.wynnventory.com/api/lootpool/items")));
        assertFalse(ApiConfig.isWynnventoryApi(URI.create("https://www.wynnventory.com.example.org/api/")));
        assertFalse(ApiConfig.isWynnventoryApi(URI.create("mailto:nobody")));
    }
}
