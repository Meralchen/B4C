package com.tacticalmc.matchmaking;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Which game ports are taken, and why.
 *
 * <p>A port is reserved the instant a map is dealt, not when the first client
 * reaches the arena: between {@code match_found} and the first seat a slow
 * client can take ten seconds, and in that window a second group used to be
 * dealt the same server. A dealt reservation is short and a live one long, so a
 * match that never starts frees its port on its own even if the arena never
 * reports back.
 *
 * <p>No HTTP or Minecraft types, so the rule can be tested directly.
 */
public final class ArenaReservations {
    /** A dealt map is held this long until the arena confirms it started. */
    public static final long DEFAULT_DEAL_MILLIS = 90_000L;
    /** A confirmed live match is held this long without a further report. */
    public static final long DEFAULT_LIVE_MILLIS = 20L * 60L * 1000L;

    private final Map<Integer, Entry> entries = new LinkedHashMap<>();
    private final long dealMillis;
    private final long liveMillis;
    private final LongSupplier clock;

    /** One held port: the match that holds it and when the hold lapses. */
    public record Entry(String matchId, long until, boolean live) {
    }

    public ArenaReservations() {
        this(DEFAULT_DEAL_MILLIS, DEFAULT_LIVE_MILLIS, System::currentTimeMillis);
    }

    public ArenaReservations(long dealMillis, long liveMillis, LongSupplier clock) {
        this.dealMillis = dealMillis;
        this.liveMillis = liveMillis;
        this.clock = clock;
    }

    /** Holds {@code port} from the moment its map is dealt. */
    public synchronized void reserveAtDeal(int port, String matchId) {
        hold(port, matchId, dealMillis, false);
    }

    /** The arena reported that the match actually started on {@code port}. */
    public synchronized void confirmLive(int port, String matchId) {
        hold(port, matchId, liveMillis, true);
    }

    /** The arena reported its match over; the port may be dealt again. */
    public synchronized void release(int port) {
        this.entries.remove(port);
    }

    /** Whether {@code port} is held right now, pruning holds that lapsed. */
    public synchronized boolean isBusy(int port) {
        Entry entry = this.entries.get(port);
        if (entry == null) {
            return false;
        }
        if (entry.until() <= this.clock.getAsLong()) {
            this.entries.remove(port);
            return false;
        }
        return true;
    }

    /** The live holds, for {@code /health}; lapsed holds are pruned first. */
    public synchronized Map<Integer, String> busyMatches() {
        prune();
        Map<Integer, String> busy = new LinkedHashMap<>();
        this.entries.forEach((port, entry) -> busy.put(port, entry.matchId()));
        return busy;
    }

    /** Every hold, live or just dealt, for tests and diagnostics. */
    public synchronized Map<Integer, Entry> entries() {
        prune();
        return Map.copyOf(this.entries);
    }

    private void hold(int port, String matchId, long millis, boolean live) {
        this.entries.put(port, new Entry(matchId == null ? "unknown" : matchId,
                this.clock.getAsLong() + millis, live));
    }

    private void prune() {
        long now = this.clock.getAsLong();
        this.entries.entrySet().removeIf(entry -> entry.getValue().until() <= now);
    }
}
