package com.tacticalmc.killcam;

import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The server's six seconds of history: one view frame per player per tick plus
 * the hits and deaths of the round, so the moment a player dies the killer's
 * last 120 frames can be sent back as a killcam.
 *
 * <p>The buffer is a ring: {@link #TICKS} frames per player, oldest dropped
 * first, which is what the six-second replay in the spec's killcam needs. It
 * knows nothing about the network beyond {@link Replay#toPacket()}, and nothing
 * about match rules — the round controller feeds it ticks, hits and deaths and
 * asks it for a replay.
 *
 * <p>Two frame flags are approximations, because the client owns them: CGM aims
 * while the item is in use, so {@code aiming} is {@code isUsingItem()}, and
 * {@code firing} is set for the tick a hit was reported rather than for every
 * shot fired into a wall.
 */
public final class KillcamBuffer {
    /** Six seconds at 20 TPS, matching the killcam packet's replay length. */
    public static final int TICKS = 120;
    /** Hits kept for the kill feed and death attribution. */
    public static final int MAX_HITS = 200;

    /** One tick of a player's view. */
    public record Frame(int tick, double x, double y, double z, float yaw, float pitch, float health,
                        String itemId, boolean aiming, boolean firing) {
    }

    /** A shot that connected, with the numbers the feed and replay show. */
    public record Hit(UUID shooter, UUID victim, int tick, float damage, boolean headshot,
                      String weaponId, double distance) {
    }

    /** A death and who caused it. */
    public record Death(UUID victim, UUID killer, int tick, String weaponId,
                        String killerName, String victimName) {
    }

    /** The killer's frames up to the fatal tick, ready to become a packet. */
    public record Replay(String killerName, String victimName, String weaponId, int round, List<Frame> frames) {
        /** Maps the replay onto the wire packet Task 16 sends. */
        public KillcamS2CPacket toPacket() {
            List<KillcamS2CPacket.Frame> wire = new ArrayList<>(this.frames.size());
            for (Frame frame : this.frames) {
                wire.add(new KillcamS2CPacket.Frame(frame.tick(), frame.x(), frame.y(), frame.z(),
                        frame.yaw(), frame.pitch(), frame.health(), frame.itemId(),
                        frame.aiming(), frame.firing()));
            }
            return new KillcamS2CPacket(this.killerName, this.victimName, this.weaponId, this.round, wire);
        }
    }

    private final int round;
    private final Map<UUID, ArrayDeque<Frame>> frames = new HashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    private final Map<UUID, Death> deaths = new HashMap<>();
    private final Set<UUID> fired = new HashSet<>();
    private int ticks;

    public KillcamBuffer(int round) {
        this.round = Math.max(0, round);
    }

    public int round() {
        return this.round;
    }

    public int ticks() {
        return this.ticks;
    }

    /** One server tick: snapshot every player's view and consume the fired flags. */
    public void tick(Collection<ServerPlayerEntity> players) {
        this.ticks++;
        if (players != null) {
            for (ServerPlayerEntity player : players) {
                if (player == null) {
                    continue;
                }
                UUID id = player.getUuid();
                ArrayDeque<Frame> history = this.frames.computeIfAbsent(id, key -> new ArrayDeque<>(TICKS));
                history.addLast(snapshot(player));
                while (history.size() > TICKS) {
                    history.removeFirst();
                }
            }
        }
        this.fired.clear();
    }

    /** Marks the shooter's next frame as firing, for a shot the server saw. */
    public void recordFired(UUID shooter) {
        if (shooter != null) {
            this.fired.add(shooter);
        }
    }

    /** Records a shot that connected, also marking the shooter's frame as firing. */
    public void recordHit(UUID shooter, UUID victim, float damage, boolean headshot,
                          String weaponId, double distance) {
        if (shooter == null || victim == null) {
            return;
        }
        this.fired.add(shooter);
        this.hits.add(new Hit(shooter, victim, this.ticks, Math.max(0.0F, damage), headshot,
                weaponId == null ? "" : weaponId, Math.max(0.0D, distance)));
        while (this.hits.size() > MAX_HITS) {
            this.hits.remove(0);
        }
    }

    /**
     * Records a death. The weapon is the killer's held item at the fatal hit; when
     * it is not supplied the last hit on the victim is used.
     */
    public void recordDeath(ServerPlayerEntity victim, ServerPlayerEntity killer, String weaponId) {
        if (victim == null) {
            return;
        }
        UUID killerId = killer == null ? null : killer.getUuid();
        String weapon = weaponId;
        if (weapon == null || weapon.isBlank()) {
            weapon = fatalWeapon(killerId, victim.getUuid());
        }
        this.deaths.put(victim.getUuid(), new Death(victim.getUuid(), killerId, this.ticks, weapon,
                killer == null ? "" : killer.getName().getString(), victim.getName().getString()));
    }

    /** The replay for a dead player, or empty when nothing was recorded for them. */
    public Optional<Replay> replayFor(UUID victim) {
        Death death = victim == null ? null : this.deaths.get(victim);
        if (death == null || death.killer() == null) {
            return Optional.empty();
        }
        ArrayDeque<Frame> history = this.frames.get(death.killer());
        if (history == null || history.isEmpty()) {
            return Optional.empty();
        }
        List<Frame> window = new ArrayList<>(history.size());
        for (Frame frame : history) {
            if (frame.tick() <= death.tick()) {
                window.add(frame);
            }
        }
        if (window.isEmpty()) {
            return Optional.empty();
        }
        if (window.size() > TICKS) {
            window = window.subList(window.size() - TICKS, window.size());
        }
        String weapon = death.weaponId();
        if (weapon == null || weapon.isBlank()) {
            weapon = window.get(window.size() - 1).itemId();
        }
        return Optional.of(new Replay(death.killerName(), death.victimName(), weapon, this.round,
                List.copyOf(window)));
    }

    public Optional<Death> death(UUID victim) {
        return victim == null ? Optional.empty() : Optional.ofNullable(this.deaths.get(victim));
    }

    /** Every hit of the round, oldest first. */
    public List<Hit> hits() {
        return List.copyOf(this.hits);
    }

    /** Hits by one shooter, oldest first. */
    public List<Hit> hitsBy(UUID shooter) {
        List<Hit> byShooter = new ArrayList<>();
        for (Hit hit : this.hits) {
            if (hit.shooter().equals(shooter)) {
                byShooter.add(hit);
            }
        }
        return byShooter;
    }

    /** The frames held for a player, oldest first; empty when they were never ticked. */
    public List<Frame> frames(UUID playerId) {
        ArrayDeque<Frame> history = playerId == null ? null : this.frames.get(playerId);
        return history == null ? List.of() : List.copyOf(history);
    }

    /** Forgets the round, for example when a new round builds its own buffer. */
    public void clear() {
        this.frames.clear();
        this.hits.clear();
        this.deaths.clear();
        this.fired.clear();
        this.ticks = 0;
    }

    private Frame snapshot(ServerPlayerEntity player) {
        UUID id = player.getUuid();
        String itemId = Registries.ITEM.getId(player.getMainHandStack().getItem()).toString();
        return new Frame(this.ticks,
                player.getX(), player.getY(), player.getZ(),
                player.getYaw(), player.getPitch(),
                player.getHealth(), itemId,
                player.isUsingItem(), this.fired.remove(id));
    }

    private String fatalWeapon(UUID killer, UUID victim) {
        for (int index = this.hits.size() - 1; index >= 0; index--) {
            Hit hit = this.hits.get(index);
            if (hit.victim().equals(victim) && (killer == null || hit.shooter().equals(killer))) {
                return hit.weaponId();
            }
        }
        return "";
    }
}
