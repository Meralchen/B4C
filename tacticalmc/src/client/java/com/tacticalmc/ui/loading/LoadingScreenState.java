package com.tacticalmc.ui.loading;

/**
 * State of the loading screen shown between the match-found countdown and the
 * arena. Deliberately free of Minecraft classes so the phase machine and the
 * indeterminate bar animation can be exercised headlessly; the screen reads it
 * and the mixins write it.
 *
 * <p>Lifecycle: {@link #begin} on {@code ConnectScreen.connect}, then
 * {@link #enterLoading} once the terrain screen is up, {@link #progress} while
 * chunks arrive, and {@link #reset} when the vanilla screen closes.
 */
public final class LoadingScreenState {
    /** A match join that has not produced a world in this long is dead. */
    public static final long MAX_LIFETIME_MILLIS = 120_000L;
    /** One full out-and-back sweep of the indeterminate bar. */
    public static final long SWEEP_PERIOD_MILLIS = 1_400L;

    public enum Phase {
        /** Nothing to show. */
        IDLE,
        /** Handshake with the match server, still on {@code ConnectScreen}. */
        CONNECTING,
        /** World is loading, the terrain screen is up. */
        LOADING,
        /** World is in, the loading screen is about to be replaced. */
        READY,
        /** The join failed or timed out. */
        FAILED
    }

    private Phase phase = Phase.IDLE;
    private String mapId = "";
    private String team = "";
    private String mode = "";
    private String address = "";
    private int players;
    private float progress;
    private String message = "";
    private long startedAt;
    private long updatedAt;

    /** Starts a loading sequence from a found match. */
    public synchronized void begin(String mapId, String team, String mode, String address, int players) {
        long now = System.currentTimeMillis();
        this.phase = Phase.CONNECTING;
        this.mapId = mapId == null ? "" : mapId;
        this.team = team == null ? "" : team;
        this.mode = mode == null ? "" : mode;
        this.address = address == null ? "" : address;
        this.players = Math.max(0, players);
        this.progress = 0.0F;
        this.message = "";
        this.startedAt = now;
        this.updatedAt = now;
    }

    /** The world started loading; safe to call every frame. */
    public synchronized void enterLoading() {
        if (this.phase == Phase.CONNECTING) {
            this.phase = Phase.LOADING;
            this.updatedAt = System.currentTimeMillis();
        }
    }

    /** Chunk-load progress in 0..1, clamped. */
    public synchronized void progress(float value) {
        if (this.phase != Phase.CONNECTING && this.phase != Phase.LOADING) {
            return;
        }
        this.progress = Math.max(0.0F, Math.min(1.0F, value));
        this.updatedAt = System.currentTimeMillis();
    }

    public synchronized void markReady() {
        if (this.phase == Phase.IDLE) {
            return;
        }
        this.phase = Phase.READY;
        this.progress = 1.0F;
        this.updatedAt = System.currentTimeMillis();
    }

    /** Records a failure; the screen keeps the last known match details. */
    public synchronized void fail(String reason) {
        this.phase = Phase.FAILED;
        this.message = reason == null || reason.isBlank() ? "could not join the match" : reason;
        this.updatedAt = System.currentTimeMillis();
    }

    public synchronized void reset() {
        this.phase = Phase.IDLE;
        this.mapId = "";
        this.team = "";
        this.mode = "";
        this.address = "";
        this.players = 0;
        this.progress = 0.0F;
        this.message = "";
        this.startedAt = 0L;
        this.updatedAt = System.currentTimeMillis();
    }

    public synchronized Phase phase() {
        return this.phase;
    }

    public synchronized String mapId() {
        return this.mapId;
    }

    public synchronized String team() {
        return this.team;
    }

    public synchronized String mode() {
        return this.mode;
    }

    public synchronized String address() {
        return this.address;
    }

    public synchronized int players() {
        return this.players;
    }

    public synchronized float progress() {
        return this.progress;
    }

    public synchronized String message() {
        return this.message;
    }

    public synchronized long elapsedMillis() {
        return this.startedAt == 0L ? 0L : Math.max(0L, System.currentTimeMillis() - this.startedAt);
    }

    public synchronized long updatedAt() {
        return this.updatedAt;
    }

    /** True while a match join is in flight and still within its lifetime. */
    public synchronized boolean isActive() {
        return (this.phase == Phase.CONNECTING || this.phase == Phase.LOADING) && !expired();
    }

    /** True when a started sequence has outlived {@link #MAX_LIFETIME_MILLIS}. */
    public synchronized boolean expired() {
        return this.startedAt != 0L && System.currentTimeMillis() - this.startedAt > MAX_LIFETIME_MILLIS;
    }

    /** 0..1 position of the indeterminate bar, ping-ponging across the track. */
    public synchronized double sweep() {
        if (this.startedAt == 0L) {
            return 0.0;
        }
        long elapsed = Math.max(0L, System.currentTimeMillis() - this.startedAt);
        double phase = (elapsed % SWEEP_PERIOD_MILLIS) / (double) SWEEP_PERIOD_MILLIS;
        return phase < 0.5D ? phase * 2.0D : (1.0D - phase) * 2.0D;
    }
}
