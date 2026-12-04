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

    /**
     * Resolves a whole queue's cards into one map. Every explicit, live card
     * must agree; a split vote falls back to the shuffled bag, so two clients
     * can never carry different maps into the same ticket. A blank card means
     * RANDOM and does not veto the other client's explicit choice.
     */
    public static String resolveAll(List<String> requested, List<String> live, Supplier<String> random) {
        if (live == null || live.isEmpty()) {
            return null;
        }
        String agreed = null;
        if (requested != null) {
            for (String raw : requested) {
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                String wanted = raw.trim().toLowerCase(Locale.ROOT);
                String matched = null;
                for (String map : live) {
                    if (map != null && map.toLowerCase(Locale.ROOT).equals(wanted)) {
                        matched = map;
                        break;
                    }
                }
                if (matched == null) {
                    continue;
                }
                if (agreed == null) {
                    agreed = matched;
                } else if (!agreed.equals(matched)) {
                    return random == null ? null : random.get();
                }
            }
        }
        return resolve(agreed, live, random);
    }
}
