package com.tacticalmc.matchmaking;

import org.junit.jupiter.api.Test;

import com.tacticalmc.arena.MapCatalog;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MapDealTest {
    private static final List<String> LIVE = List.of("chalet", "house", "gta-5-galaxy-super-yacht");

    @Test
    void randomFallsBackToTheDealtMap() {
        assertEquals("house", MapDeal.resolve(null, LIVE, () -> "house"));
        assertEquals("house", MapDeal.resolve("", LIVE, () -> "house"));
    }

    @Test
    void everyBundledMapCanBeDealtBeforeTheBagRefills() {
        List<String> bundled = MapCatalog.ids();

        for (String map : bundled) {
            assertEquals(map, MapDeal.resolve(map, bundled, () -> "house"));
        }
        assertEquals("house", MapDeal.resolve(null, bundled, () -> "house"));
    }

    @Test
    void aLiveCardIsHonouredExactly() {
        assertEquals("gta-5-galaxy-super-yacht",
                MapDeal.resolve("GTA-5-GALAXY-SUPER-YACHT", LIVE, () -> "house"));
        assertEquals("chalet", MapDeal.resolve("chalet", LIVE, () -> "house"));
    }

    @Test
    void aStaleCardIsNeverPutOnATicket() {
        assertEquals("house", MapDeal.resolve("frutiger-aero-mall-1-1", LIVE, () -> "house"));
        assertNull(MapDeal.resolve("chalet", List.of(), () -> "house"));
        assertNull(MapDeal.resolve(null, LIVE, null));
    }

    @Test
    void twoClientsOnTheSameCardConvergeOnThatMap() {
        assertEquals("chalet", MapDeal.resolveAll(
                List.of("chalet", "CHALET"), LIVE, () -> "house"));
        assertEquals("chalet", MapDeal.resolveAll(
                List.of("chalet", ""), LIVE, () -> "house"));
    }

    @Test
    void splitOrStaleCardsConvergeOnOneFallbackInsteadOfDiffering() {
        assertEquals("house", MapDeal.resolveAll(
                List.of("chalet", "gta-5-galaxy-super-yacht"), LIVE, () -> "house"));
        assertEquals("chalet", MapDeal.resolveAll(
                List.of("chalet", "not-a-map"), LIVE, () -> "house"));
        assertNull(MapDeal.resolveAll(List.of("chalet"), List.of(), () -> "house"));
    }
}
