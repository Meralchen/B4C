package com.tacticalmc.arena;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class MapCatalogTest {
    @Test
    void theRotationIsTheFiveBundledPlayableMaps() {
        List<String> ids = MapCatalog.ids();

        assertEquals(5, ids.size());
        assertEquals(5, new HashSet<>(ids).size(), "map ids must stay unique");
        assertEquals(List.of(
                "chalet",
                "house",
                "frutiger-aero-mall-1-1",
                "frutiger-aero-spawn",
                "gta-5-galaxy-super-yacht"), ids);
        for (String id : ids) {
            assertFalse(MapCatalog.displayName(id).isBlank(), id + " needs a lobby name");
        }
    }
}
