package com.tacticalmc.ui.screen;

import java.util.ArrayList;
import java.util.List;

/**
 * The loadout screen's state, separate from its drawing and from the packets:
 * which classes the server offered, which one the local player has picked, the
 * ready flag and the clock. Pure Java on purpose, so the selection rules can be
 * checked without a display or a running client.
 *
 * <p>The server is the authority: the selected id comes from the last
 * {@code LoadoutStateS2CPacket}, and {@link #selecting} only decides what the
 * screen highlights while the reply is in flight. An id the server did not
 * offer is ignored, so a stale packet cannot highlight a class that no longer
 * exists.
 */
public final class LoadoutView {
    /** One class row. */
    public record Row(String classId, String label, int index, boolean selected) {
    }

    /** Below this many seconds the clock is drawn in red, per the HUD spec. */
    public static final int LOW_TIME_SECONDS = 15;

    private final List<String> classIds;
    private final String selectedId;
    private final boolean ready;
    private final int readyCount;
    private final int totalPlayers;
    private final int timerSeconds;

    private LoadoutView(List<String> classIds, String selectedId, boolean ready,
                        int readyCount, int totalPlayers, int timerSeconds) {
        this.classIds = List.copyOf(classIds);
        this.selectedId = selectedId == null ? "" : selectedId;
        this.ready = ready;
        this.totalPlayers = Math.max(0, totalPlayers);
        this.readyCount = Math.max(0, Math.min(this.totalPlayers, readyCount));
        this.timerSeconds = Math.max(0, timerSeconds);
    }

    /**
     * @param classIds     the ids the server offered, in display order
     * @param selectedId   the local player's class, or blank before the server
     *                     has sent one
     * @param ready        the local player's ready flag
     * @param readyCount   players of the match who are ready
     * @param totalPlayers players in the match
     * @param timerSeconds seconds left in the loadout phase
     */
    public static LoadoutView of(List<String> classIds, String selectedId, boolean ready,
                                 int readyCount, int totalPlayers, int timerSeconds) {
        return new LoadoutView(classIds == null ? List.of() : classIds, selectedId, ready,
                readyCount, totalPlayers, timerSeconds);
    }

    /** One row per class, in server order. */
    public List<Row> rows() {
        List<Row> rows = new ArrayList<>(this.classIds.size());
        for (int index = 0; index < this.classIds.size(); index++) {
            String classId = this.classIds.get(index);
            rows.add(new Row(classId, displayName(classId), index, isSelected(classId)));
        }
        return List.copyOf(rows);
    }

    public List<String> classIds() {
        return this.classIds;
    }

    public String selectedId() {
        return this.selectedId;
    }

    public String selectedLabel() {
        return this.selectedId.isBlank() ? "" : displayName(this.selectedId);
    }

    /** The selected row, or -1 when nothing (or something unknown) is selected. */
    public int selectedIndex() {
        return this.classIds.indexOf(this.selectedId);
    }

    public boolean selected() {
        return selectedIndex() >= 0;
    }

    /** The same view with {@code classId} selected; ignored when it was not offered. */
    public LoadoutView selecting(String classId) {
        if (classId == null || !this.classIds.contains(classId)) {
            return this;
        }
        return new LoadoutView(this.classIds, classId, this.ready, this.readyCount,
                this.totalPlayers, this.timerSeconds);
    }

    /** Selects row {@code index}; out-of-range values leave the view alone. */
    public LoadoutView selectingIndex(int index) {
        if (index < 0 || index >= this.classIds.size()) {
            return this;
        }
        return selecting(this.classIds.get(index));
    }

    /** Moves the selection by {@code step} rows, wrapping; a no-op with no rows. */
    public LoadoutView stepping(int step) {
        int size = this.classIds.size();
        if (size == 0) {
            return this;
        }
        int from = Math.max(0, selectedIndex());
        int to = Math.floorMod(from + step, size);
        return selectingIndex(to);
    }

    public LoadoutView withReady(boolean ready) {
        return new LoadoutView(this.classIds, this.selectedId, ready, this.readyCount,
                this.totalPlayers, this.timerSeconds);
    }

    public boolean ready() {
        return this.ready;
    }

    /** Label for the ready button: the action, not the state. */
    public String readyLabel() {
        return this.ready ? "UNREADY" : "READY";
    }

    public int readyCount() {
        return this.readyCount;
    }

    public int totalPlayers() {
        return this.totalPlayers;
    }

    /** {@code 3 / 12 READY}, or {@code NO MATCH} before any roster arrives. */
    public String readyText() {
        if (this.totalPlayers <= 0) {
            return "NO MATCH";
        }
        return this.readyCount + " / " + this.totalPlayers + " READY";
    }

    public int timerSeconds() {
        return this.timerSeconds;
    }

    /**
     * The clock, or {@code WAITING} once it has run out: the server holds the
     * loadout open until every player is ready, so a flat 0:00 is not the end.
     */
    public String timerLabel() {
        return this.timerSeconds <= 0 ? "WAITING" : timerText();
    }

    /** {@code M:SS}, clamped at zero. */
    public String timerText() {
        int minutes = this.timerSeconds / 60;
        int seconds = this.timerSeconds % 60;
        return minutes + ":" + (seconds < 10 ? "0" : "") + seconds;
    }

    public boolean timerLow() {
        return this.timerSeconds <= LOW_TIME_SECONDS;
    }

    /** {@code "assault"} to {@code "Assault"}; blank stays blank. */
    public static String displayName(String classId) {
        if (classId == null || classId.isBlank()) {
            return "";
        }
        String trimmed = classId.trim();
        return Character.toUpperCase(trimmed.charAt(0)) + trimmed.substring(1);
    }

    private boolean isSelected(String classId) {
        return !this.selectedId.isBlank() && this.selectedId.equals(classId);
    }
}
