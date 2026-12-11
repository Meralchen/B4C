package com.tacticalmc.client;

import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutStateS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ObjectiveStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.hud.HudState;
import com.tacticalmc.network.packet.s2c.WaypointS2CPacket;

/**
 * The last match packets the server sent, kept on the client so the screens and
 * the HUD (Tasks 17–21) have one place to read them from instead of each
 * registering their own receivers.
 *
 * <p>Written on the client thread by {@link TacticalClient}, read by the
 * renderers; every value is nullable until the server has sent it.
 */
public final class ClientGameState {
    private static volatile MatchStateS2CPacket match;
    private static volatile ObjectiveStateS2CPacket objective;
    private static volatile ScoreboardS2CPacket scoreboard;
    private static volatile LoadoutOptionsS2CPacket loadoutOptions;
    private static volatile LoadoutStateS2CPacket loadoutState;
    private static volatile KillcamS2CPacket killcam;
    private static volatile WaypointS2CPacket waypoints;
    private static volatile java.util.List<com.tacticalmc.match.CareerLog.Entry> career = java.util.List.of();
    private static volatile boolean inMatchSession;
    private static final HudState HUD = new HudState();

    public static MatchStateS2CPacket match() {
        return match;
    }

    public static void match(MatchStateS2CPacket packet) {
        match = packet;
        if (packet != null && packet.matchId() != null && !packet.matchId().isBlank()) {
            inMatchSession = true;
        }
        // Match state only reaches a seated player: this is the arena's proof
        // that the ticket was accepted and the seat watchdog can stand down.
        com.tacticalmc.matchmaking.ClientMatchmaking.get().onSeatConfirmed();
    }

    /** The hostage objective's last state: waiting, carried, rescued or idle. */
    public static ObjectiveStateS2CPacket objective() {
        return objective;
    }

    public static void objective(ObjectiveStateS2CPacket packet) {
        objective = packet;
    }

    public static ScoreboardS2CPacket scoreboard() {
        return scoreboard;
    }

    public static void scoreboard(ScoreboardS2CPacket packet) {
        scoreboard = packet;
    }

    public static LoadoutOptionsS2CPacket loadoutOptions() {
        return loadoutOptions;
    }

    public static void loadoutOptions(LoadoutOptionsS2CPacket packet) {
        loadoutOptions = packet;
    }

    public static LoadoutStateS2CPacket loadoutState() {
        return loadoutState;
    }

    public static void loadoutState(LoadoutStateS2CPacket packet) {
        loadoutState = packet;
    }

    public static KillcamS2CPacket killcam() {
        return killcam;
    }

    /**
     * True while a tactical match is running, so vanilla HUD parts stay
     * untouched outside one. The last packet keeps saying QUEUE between matches,
     * and that is not a match: the lobby gets its vanilla crosshair, hearts and
     * TAB list back.
     */
    public static boolean inMatch() {
        MatchStateS2CPacket current = match;
        return current != null && !"QUEUE".equals(current.phase());
    }

    /** The live HUD's feed, banners and hit marker. */
    public static HudState hud() {
        return HUD;
    }

    public static WaypointS2CPacket waypoints() {
        return waypoints;
    }

    public static void waypoints(WaypointS2CPacket packet) {
        waypoints = packet;
    }

    public static void career(java.util.List<com.tacticalmc.match.CareerLog.Entry> entries) {
        career = entries == null ? java.util.List.of() : java.util.List.copyOf(entries);
    }

    public static java.util.List<com.tacticalmc.match.CareerLog.Entry> career() {
        return career;
    }

    public static void killcam(KillcamS2CPacket packet) {
        killcam = packet;
    }

    /**
     * True from the first match state of a seated player until the connection
     * ends. It survives ROUND_END and CELEBRATION on purpose: the vanilla death
     * screen must stay away for the whole match, not only while the phase is
     * LIVE.
     */
    public static boolean inMatchSession() {
        return inMatchSession;
    }

    /** The phase id of the last match state, or {@code QUEUE} before one arrives. */
    public static String phase() {
        MatchStateS2CPacket current = match;
        return current == null ? "QUEUE" : current.phase();
    }

    /**
     * Phases where the result screen owns the whole view: the in-match HUD must
     * stand down so its score strip, clock and objective cannot sit on top of
     * the letterbox and bury VICTORY.
     */
    public static boolean cinematicPhase() {
        String phase = phase();
        return "QUEUE".equals(phase) || "MAP_INTRO".equals(phase)
                || "MATCH_END".equals(phase) || "CELEBRATION".equals(phase);
    }

    /** True while the result owns the screen, so no gameplay HUD may draw over it. */
    public static boolean resultPhase() {
        String phase = phase();
        return "ROUND_END".equals(phase) || cinematicPhase() && !"QUEUE".equals(phase);
    }

    /** Forgets everything, for example when the connection drops. */
    public static void clear() {
        inMatchSession = false;
        match = null;
        objective = null;
        scoreboard = null;
        loadoutOptions = null;
        loadoutState = null;
        killcam = null;
        waypoints = null;
        HUD.reset();
    }

    private ClientGameState() {
    }
}
