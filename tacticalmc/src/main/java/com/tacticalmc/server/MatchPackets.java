package com.tacticalmc.server;

import com.tacticalmc.killcam.KillcamBuffer;
import com.tacticalmc.loadout.CgmBridge;
import com.tacticalmc.loadout.GameClass;
import com.tacticalmc.loadout.LoadoutService;
import com.tacticalmc.loadout.LoadoutStore;
import com.tacticalmc.arena.Arena;
import com.tacticalmc.arena.ArenaPoint;
import com.tacticalmc.entity.HostageEntity;
import com.tacticalmc.match.HostageObjective;
import com.tacticalmc.match.MatchPhase;
import com.tacticalmc.match.RoundController;
import com.tacticalmc.match.Team;
import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutStateS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.PodiumS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.network.packet.s2c.WaypointS2CPacket;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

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
        Team winner = controller.state().matchWinner();
        Team roundWinner = controller.state().roundWinner();
        // The real team goes out even while spectating: the result screen asks
        // "did my side win", and a winner who died in the last round is still a
        // winner. Spectator is only for players without a side.
        return new MatchStateS2CPacket(
                controller.state().matchId(),
                phase.id(),
                controller.state().mapId(),
                team == null ? SPECTATOR : team.tag(),
                controller.state().round(),
                controller.state().attackerScore(),
                controller.state().defenderScore(),
                controller.state().secondsRemaining(),
                controller.state().alive(Team.ALPHA),
                controller.state().alive(Team.BRAVO),
                winner == null ? null : winner.tag(),
                roundWinner == null ? null : roundWinner.tag(),
                controller.state().roundReason());
    }

    /** The authored six-seat row, centred for the celebration camera. */
    public static PodiumS2CPacket podium(RoundController controller) {
        Arena.PodiumRow row = controller.podiumCameraRow() != null
                ? controller.podiumCameraRow() : controller.arena().podiumRow();
        return new PodiumS2CPacket(row.centerX(), row.centerY(), row.centerZ(), row.halfWidth());
    }

    /** The idle queue state, sent to every player when a match is torn down. */
    public static MatchStateS2CPacket none() {
        return new MatchStateS2CPacket("", MatchPhase.QUEUE.id(), "", SPECTATOR, 0, 0, 0, 0, 0, 0,
                null, null, null);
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
                    line.assists(),
                    line.score(),
                    ping(controller, line.id()),
                    line.alive(),
                    line.id().equals(carrier)));
        }
        return new ScoreboardS2CPacket(rows);
    }

    /**
     * The five classes with every CGM id the client may offer in each slot, the
     * class's own weapon first. This is the same list the server validates a
     * choice against, so a row the screen shows is always a row it accepts.
     */
    public static LoadoutOptionsS2CPacket loadoutOptions() {
        List<LoadoutOptionsS2CPacket.ClassOption> classes = new ArrayList<>();
        for (GameClass gameClass : GameClass.values()) {
            classes.add(new LoadoutOptionsS2CPacket.ClassOption(
                    gameClass.id(),
                    LoadoutService.primaryOptions(gameClass),
                    LoadoutService.secondaryOptions(gameClass),
                    gadgetIds(gameClass)));
        }
        return new LoadoutOptionsS2CPacket(classes);
    }

    /** Who picked what, and whether they are ready, while the loadout is open. */
    public static LoadoutStateS2CPacket loadoutState(RoundController controller, java.util.function.Predicate<UUID> ready) {
        List<LoadoutStateS2CPacket.Entry> entries = new ArrayList<>();
        for (RoundController.PlayerStats line : controller.stats()) {
            GameClass gameClass = LoadoutStore.get(line.id());
            LoadoutStore.Choice choice = LoadoutStore.choice(line.id(), gameClass);
            // Report the guns the player will actually spawn with, not just the
            // picks: a blank slot resolves to the class's own weapon.
            String primaryId = CgmBridge.id(LoadoutService.primary(gameClass, choice.primaryId()).itemKey());
            String secondaryId = CgmBridge.id(LoadoutService.secondary(gameClass, choice.secondaryId()).itemKey());
            entries.add(new LoadoutStateS2CPacket.Entry(
                    line.id(),
                    line.name(),
                    line.team() == null ? SPECTATOR : line.team().tag(),
                    gameClass.id(),
                    valueOrEmpty(primaryId),
                    valueOrEmpty(secondaryId),
                    gameClass.gadgets().isEmpty() ? "" : valueOrEmpty(CgmBridge.id(gameClass.gadgets().get(0).gadget().itemKey())),
                    ready != null && ready.test(line.id())));
        }
        return new LoadoutStateS2CPacket(controller.state().phase() == MatchPhase.LOADOUT, entries);
    }

    /**
     * The world markers one player should see: the hostage (attackers always,
     * defenders once it has been found) or its carrier, and the extraction pad.
     * An entity id of -1 means the marker is static.
     */
    public static WaypointS2CPacket waypoints(RoundController controller, ServerPlayerEntity player) {
        List<WaypointS2CPacket.Waypoint> markers = new ArrayList<>();
        HostageObjective objective = controller.objective();
        if (objective == null || objective.arena() == null) {
            return new WaypointS2CPacket(markers);
        }
        Team team = player == null ? null : controller.teamOf(player.getUuid());
        boolean hiddenFromDefenders = team != Team.ALPHA && !objective.isFound();
        boolean inPlay = objective.state() != HostageObjective.State.IDLE && !objective.isRescued();
        if (inPlay && !hiddenFromDefenders) {
            Vec3d at = objective.position();
            boolean carried = objective.isTaken();
            markers.add(new WaypointS2CPacket.Waypoint(
                    WaypointS2CPacket.Type.HOSTAGE,
                    carried ? "CARRIER" : "HOSTAGE",
                    at.x, at.y, at.z,
                    carried ? carrierEntityId(controller, objective.carrier()) : entityId(objective.entity())));
        }
        Arena arena = objective.arena();
        ArenaPoint extraction = arena.extraction();
        if (extraction != null) {
            markers.add(new WaypointS2CPacket.Waypoint(
                    WaypointS2CPacket.Type.EXTRACTION,
                    "EXTRACTION",
                    extraction.x() + 0.5D, extraction.y() + 0.5D, extraction.z() + 0.5D,
                    -1));
        }
        return new WaypointS2CPacket(markers);
    }

    private static int carrierEntityId(RoundController controller, UUID carrier) {
        if (carrier == null) {
            return -1;
        }
        for (ServerPlayerEntity player : controller.players()) {
            if (carrier.equals(player.getUuid())) {
                return player.getId();
            }
        }
        return -1;
    }

    private static int entityId(Entity entity) {
        return entity == null || entity.isRemoved() ? -1 : entity.getId();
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
            // No participant: the client shows a dash. A real 0 ms (loopback) is a ping.
            return -1;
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

    private static String valueOrEmpty(String id) {
        return id == null ? "" : id;
    }

    private MatchPackets() {
    }
}
