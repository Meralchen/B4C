package com.tacticalmc.server;

import com.tacticalmc.killcam.KillcamBuffer;
import com.tacticalmc.loadout.CgmBridge;
import com.tacticalmc.loadout.GameClass;
import com.tacticalmc.loadout.LoadoutStore;
import com.tacticalmc.match.MatchPhase;
import com.tacticalmc.match.RoundController;
import com.tacticalmc.match.Team;
import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutStateS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Builds the packets that carry a match to its clients. Kept free of sending so
 * the payloads can be built and checked without a network, and so the round
 * controller never imports a packet class.
 */
public final class MatchPackets {
    /** Team tag for a player watching rather than playing. */
    public static final String SPECTATOR = "SPECTATOR";

    /** The phase, map, score and clock as one player should see them. */
    public static MatchStateS2CPacket state(RoundController controller, ServerPlayerEntity player) {
        MatchPhase phase = controller.state().phase();
        Team team = player == null ? null : controller.teamOf(player.getUuid());
        boolean spectator = player != null && controller.stats().stream()
                .anyMatch(line -> line.id().equals(player.getUuid()) && line.spectator());
        Team winner = controller.state().matchWinner();
        return new MatchStateS2CPacket(
                controller.state().matchId(),
                phase.id(),
                controller.state().mapId(),
                team == null || spectator ? SPECTATOR : team.tag(),
                controller.state().round(),
                controller.state().attackerScore(),
                controller.state().defenderScore(),
                controller.state().secondsRemaining(),
                controller.state().alive(Team.ALPHA),
                controller.state().alive(Team.BRAVO),
                winner == null ? null : winner.tag());
    }

    /** Every player in the match, with their kill counts, score and ping. */
    public static ScoreboardS2CPacket scoreboard(RoundController controller) {
        UUID carrier = controller.objective() == null ? null : controller.objective().carrier();
        List<ScoreboardS2CPacket.Row> rows = new ArrayList<>();
        for (RoundController.PlayerStats line : controller.stats()) {
            rows.add(new ScoreboardS2CPacket.Row(
                    line.id(),
                    line.name(),
                    line.team() == null ? SPECTATOR : line.team().tag(),
                    line.kills(),
                    line.deaths(),
                    0,
                    line.score(),
                    ping(controller, line.id()),
                    line.alive(),
                    line.id().equals(carrier)));
        }
        return new ScoreboardS2CPacket(rows);
    }

    /** The five classes with the configured CGM ids the client may show. */
    public static LoadoutOptionsS2CPacket loadoutOptions() {
        List<LoadoutOptionsS2CPacket.ClassOption> classes = new ArrayList<>();
        for (GameClass gameClass : GameClass.values()) {
            classes.add(new LoadoutOptionsS2CPacket.ClassOption(
                    gameClass.id(),
                    singleOrEmpty(CgmBridge.id(gameClass.primary().itemKey())),
                    singleOrEmpty(CgmBridge.id(gameClass.secondary().itemKey())),
                    gadgetIds(gameClass)));
        }
        return new LoadoutOptionsS2CPacket(classes);
    }

    /** Who picked what, and whether they are ready, while the loadout is open. */
    public static LoadoutStateS2CPacket loadoutState(RoundController controller, java.util.function.Predicate<UUID> ready) {
        List<LoadoutStateS2CPacket.Entry> entries = new ArrayList<>();
        for (RoundController.PlayerStats line : controller.stats()) {
            GameClass gameClass = LoadoutStore.get(line.id());
            entries.add(new LoadoutStateS2CPacket.Entry(
                    line.id(),
                    line.name(),
                    line.team() == null ? SPECTATOR : line.team().tag(),
                    gameClass.id(),
                    valueOrEmpty(CgmBridge.id(gameClass.primary().itemKey())),
                    valueOrEmpty(CgmBridge.id(gameClass.secondary().itemKey())),
                    gameClass.gadgets().isEmpty() ? "" : valueOrEmpty(CgmBridge.id(gameClass.gadgets().get(0).gadget().itemKey())),
                    ready != null && ready.test(line.id())));
        }
        return new LoadoutStateS2CPacket(controller.state().phase() == MatchPhase.LOADOUT, entries);
    }

    /** The wire packet for a recorded killcam. */
    public static KillcamS2CPacket killcam(KillcamBuffer.Replay replay) {
        return replay.toPacket();
    }

    private static int ping(RoundController controller, UUID playerId) {
        RoundController.Participant participant = null;
        for (RoundController.Participant candidate : controller.participants()) {
            if (candidate.id().equals(playerId)) {
                participant = candidate;
            }
        }
        if (participant == null) {
            return 0;
        }
        return Math.max(0, participant.player().pingMilliseconds);
    }

    private static List<String> gadgetIds(GameClass gameClass) {
        List<String> ids = new ArrayList<>();
        for (GameClass.GadgetStack stack : gameClass.gadgets()) {
            String id = CgmBridge.id(stack.gadget().itemKey());
            if (id != null && !ids.contains(id)) {
                ids.add(id);
            }
        }
        return ids;
    }

    private static List<String> singleOrEmpty(String id) {
        return id == null || id.isBlank() ? List.of() : List.of(id);
    }

    private static String valueOrEmpty(String id) {
        return id == null ? "" : id;
    }

    private MatchPackets() {
    }
}
