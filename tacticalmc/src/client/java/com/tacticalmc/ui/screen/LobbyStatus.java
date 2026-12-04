package com.tacticalmc.ui.screen;

import com.tacticalmc.matchmaking.ClientMatchCache;

/**
 * Turns the matchmaking cache into what the lobby shows: seat count, progress,
 * status line, button label and what that button does. Free of Minecraft
 * classes so every phase can be checked headlessly, which keeps the screen a
 * thin renderer.
 */
public final class LobbyStatus {
    /** The coordinator's hard cap, mirrored from {@code MatchmakingCoordinatorServer}. */
    public static final int MAX_SEATS = 12;

    /** What the primary button does. */
    public enum Action {
        NONE,
        FIND_MATCH,
        LEAVE_QUEUE
    }

    /** How the status line is coloured. */
    public enum Tone {
        NEUTRAL,
        ALERT,
        SUCCESS
    }

    public record View(
            int filledSeats,
            int totalSeats,
            float progress,
            String status,
            Tone tone,
            String primaryLabel,
            Action action,
            boolean primaryEnabled,
            boolean queued,
            String hint) {
    }

    private LobbyStatus() {
    }

    /**
     * @param phase             current cache phase
     * @param queued            players the coordinator reports waiting
     * @param needed            the coordinator's minimum, or 0 before the first frame
     * @param position          this player's 1-based queue position, or -1
     * @param state             why the queue is waiting, as the coordinator says
     * @param message           the cache's last error text, if any
     * @param configuredMinimum {@code minPlayersToStart} from the config, used
     *                          until the coordinator reports its own value
     */
    public static View of(
            ClientMatchCache.Phase phase,
            ClientMatchCache.QueueState state,
            int queued,
            int needed,
            int position,
            String message,
            int configuredMinimum) {
        // The lobby always advertises the twelve seats a 6v6 match can hold.
        // `needed` is the coordinator's start threshold, not the queue's
        // capacity: using it as the denominator made two waiting players show
        // as "1 / 1" whenever the test minimum was one.
        int totalSeats = MAX_SEATS;
        int filledSeats = Math.max(0, Math.min(totalSeats, queued));
        float progress = (float) filledSeats / (float) totalSeats;
        String detail = message == null ? "" : message.trim();
        return switch (phase) {
            case IDLE -> new View(filledSeats, totalSeats, progress, "NOT IN QUEUE", Tone.NEUTRAL,
                    "FIND MATCH", Action.FIND_MATCH, true, false,
                    "ENTER  FIND MATCH      ESC  BACK");
            case CONNECTING -> new View(filledSeats, totalSeats, progress,
                    "CONTACTING THE MATCHMAKING SERVER", Tone.NEUTRAL,
                    "CONNECTING", Action.NONE, false, true,
                    "PLEASE WAIT");
            case QUEUED -> new View(filledSeats, totalSeats, progress,
                    queueStatus(state, filledSeats, totalSeats, position),
                    state == ClientMatchCache.QueueState.SERVER_BUSY ? Tone.ALERT : Tone.NEUTRAL,
                    "LEAVE QUEUE", Action.LEAVE_QUEUE, true, true,
                    "ESC  LEAVE QUEUE");
            case MATCH_FOUND, CONNECTING_TO_MATCH, IN_MATCH -> new View(totalSeats, totalSeats, 1.0F,
                    "MATCH FOUND  //  JOINING THE SERVER", Tone.SUCCESS,
                    "MATCH FOUND", Action.NONE, false, true,
                    "PLEASE WAIT");
            case DISCONNECTED -> new View(0, totalSeats, 0.0F,
                    detail.isEmpty() ? "DISCONNECTED FROM THE MATCHMAKING SERVER" : detail,
                    Tone.ALERT, "RECONNECT", Action.FIND_MATCH, true, false,
                    "ENTER  RECONNECT      ESC  BACK");
            case FAILED -> new View(filledSeats, totalSeats, progress,
                    detail.isEmpty() ? "MATCHMAKING FAILED" : detail,
                    Tone.ALERT, "TRY AGAIN", Action.FIND_MATCH, true, false,
                    "ENTER  TRY AGAIN      ESC  BACK");
        };
    }

    /**
     * The waiting line. It never counts down to a start that cannot happen: a
     * short queue says how many players it still needs, a group whose maps are
     * all playing says the server is busy, and only a group that can be dealt a
     * match sees the forming line.
     */
    private static String queueStatus(
            ClientMatchCache.QueueState state, int filled, int total, int position) {
        return switch (state) {
            case WAITING_FOR_PLAYERS -> "WAITING FOR PLAYERS  //  " + filled + " OF " + total;
            case SERVER_BUSY -> "SERVER BUSY  //  WAITING FOR A FREE SERVER";
            case READY -> "MATCH FORMING  //  STARTING";
            case UNKNOWN -> position > 0
                    ? "SEARCHING FOR MATCH  //  POSITION " + position
                    : "SEARCHING FOR MATCH";
        };
    }

    /** Seat totals stay inside 1..12 so the grid and the bar always have a size. */
    public static int clampSeats(int value) {
        return Math.max(1, Math.min(MAX_SEATS, value));
    }
}
