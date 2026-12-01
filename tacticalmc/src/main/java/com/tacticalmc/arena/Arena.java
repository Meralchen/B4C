package com.tacticalmc.arena;

import com.tacticalmc.match.Team;

import java.util.ArrayList;
import java.util.List;

/**
 * One map's points: where each side spawns, where the hostage waits, where the
 * extraction circle is, where the podium stands and how wide that circle is.
 *
 * <p>The same object is produced by the procedural builder (Task 10) and by
 * {@link ArenaIO} for an authored map, so the round controller never needs to
 * know which kind it got. Points are absolute world coordinates; spawns wrap
 * when a side has fewer than six entries.
 */
public final class Arena {
    /** Default extraction radius from the game spec. */
    public static final double DEFAULT_EXTRACTION_RADIUS = 3.5;
    /** Mode every arena in the rotation runs. */
    public static final String MODE_HOSTAGE_RESCUE = "HOSTAGE RESCUE";

    private final String id;
    private final String name;
    private final String mode;
    private final List<ArenaPoint> alphaSpawns = new ArrayList<>();
    private final List<ArenaPoint> bravoSpawns = new ArrayList<>();
    private ArenaPoint center = new ArenaPoint(0, 0, 0);
    private ArenaPoint hostage;
    private ArenaPoint extraction;
    private ArenaPoint podium;
    private double extractionRadius = DEFAULT_EXTRACTION_RADIUS;

    /**
     * @param id   coordinator map id, lowercase, for example {@code chalet}
     * @param name display name, for example {@code CHALET}
     * @param mode mode line, normally {@link #MODE_HOSTAGE_RESCUE}
     */
    public Arena(String id, String name, String mode) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("arena id is required");
        }
        String resolvedId = id.trim();
        this.id = resolvedId;
        this.name = name == null || name.isBlank() ? resolvedId.toUpperCase(java.util.Locale.ROOT) : name.trim();
        this.mode = mode == null || mode.isBlank() ? MODE_HOSTAGE_RESCUE : mode.trim();
    }

    public String id() {
        return this.id;
    }

    public String name() {
        return this.name;
    }

    public String mode() {
        return this.mode;
    }

    public Arena center(ArenaPoint point) {
        if (point != null) {
            this.center = point;
        }
        return this;
    }

    public Arena hostage(ArenaPoint point) {
        this.hostage = point;
        return this;
    }

    public Arena extraction(ArenaPoint point) {
        this.extraction = point;
        return this;
    }

    public Arena podium(ArenaPoint point) {
        this.podium = point;
        return this;
    }

    public Arena extractionRadius(double radius) {
        if (radius > 0.0D) {
            this.extractionRadius = radius;
        }
        return this;
    }

    public Arena spawns(Team team, List<ArenaPoint> points) {
        if (points == null) {
            return this;
        }
        List<ArenaPoint> target = team == Team.ALPHA ? this.alphaSpawns : this.bravoSpawns;
        target.clear();
        for (ArenaPoint point : points) {
            addSpawn(team, point);
        }
        return this;
    }

    public Arena addSpawn(Team team, ArenaPoint point) {
        if (point == null) {
            return this;
        }
        List<ArenaPoint> target = team == Team.ALPHA ? this.alphaSpawns : this.bravoSpawns;
        target.add(point);
        return this;
    }

    public ArenaPoint center() {
        return this.center;
    }

    public ArenaPoint hostage() {
        return this.hostage;
    }

    public ArenaPoint extraction() {
        return this.extraction;
    }

    public ArenaPoint podium() {
        return this.podium == null ? this.center : this.podium;
    }

    public double extractionRadius() {
        return this.extractionRadius;
    }

    public List<ArenaPoint> spawns(Team team) {
        return List.copyOf(team == Team.ALPHA ? this.alphaSpawns : this.bravoSpawns);
    }

    /** Spawn for player {@code index} on {@code team}; wraps and falls back to the centre. */
    public ArenaPoint spawnFor(Team team, int index) {
        List<ArenaPoint> points = team == Team.ALPHA ? this.alphaSpawns : this.bravoSpawns;
        if (points.isEmpty()) {
            return this.center;
        }
        return points.get(Math.floorMod(index, points.size()));
    }

    /** Where spectators and the celebration camera look from. */
    public ArenaPoint spectatorPoint() {
        return this.center.offset(0, 12, 0);
    }

    /** One of six podium positions for the winning line-up. */
    public ArenaPoint podiumSlot(int index) {
        int[] dx = {-2, 0, 2, -1, 1, 0};
        int[] dz = {0, 0, 0, 1, 1, 2};
        int slot = Math.floorMod(index, dx.length);
        return podium().offset(dx[slot], 2, dz[slot]);
    }

    /** True when the points a round needs are all present. */
    public boolean isPlayable() {
        return this.hostage != null
                && this.extraction != null
                && !this.alphaSpawns.isEmpty()
                && !this.bravoSpawns.isEmpty();
    }
}
