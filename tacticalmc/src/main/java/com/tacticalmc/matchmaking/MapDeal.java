package com.tacticalmc.matchmaking;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The one place that turns a queue's requested card into the map actually
 * dealt. An explicit card is honoured only while that map is live; RANDOM (a
 * blank/null request) and a card whose server has gone away fall back to the
 * shuffled bag, so a ticket can never carry a world the client cannot join.
 */
public final class MapDeal {
    private MapDeal() {
    }

    public static String resolve(String requested, List<String> live, Supplier<String> random) {
        if (live == null || live.isEmpty()) {
            return null;
        }
        if (requested != null && !requested.isBlank()) {
            String wanted = requested.trim().toLowerCase(Locale.ROOT);
            for (String map : live) {
                if (map != null && map.toLowerCase(Locale.ROOT).equals(wanted)) {
                    return map;
                }
            }
        }
        return random == null ? null : random.get();
    }
}
