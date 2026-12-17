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
    private String source = "";
    private String world = "";
    private double borderRadius;
    private boolean checked;
    private final List<IntroPoint> introPoints = new ArrayList<>();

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

    /** Archive or folder this arena was classified from. */
    public Arena source(String value) {
        this.source = value == null ? "" : value.trim();
        return this;
    }

    public String source() {
        return this.source;
    }

    /** Server level (folder under the game directory) this arena belongs to. */
    public Arena world(String value) {
        this.world = value == null ? "" : value.trim();
        return this;
    }

    public String world() {
        return this.world;
    }

    /** Radius of the playable border around the arena, or zero when unset. */
    public Arena borderRadius(double radius) {
        this.borderRadius = Math.max(0.0D, radius);
        return this;
    }

    public double borderRadius() {
        return this.borderRadius;
    }

    /** Whether an operator has run /b4c arena check successfully. */
    public Arena checked(boolean value) {
        this.checked = value;
        return this;
    }

    public boolean checked() {
        return this.checked;
    }

    public Arena introPoints(List<IntroPoint> points) {
        this.introPoints.clear();
        if (points != null) {
            this.introPoints.addAll(points);
        }
        return this;
    }

    /** Adds or replaces the intro camera point at {@code index} (zero based). */
    public Arena setIntro(int index, IntroPoint point) {
        if (point == null || index < 0 || index > 31) {
            return this;
        }
        while (this.introPoints.size() <= index) {
            this.introPoints.add(null);
        }
        this.introPoints.set(index, point);
        return this;
    }

    public List<IntroPoint> introPoints() {
        return this.introPoints.stream().filter(java.util.Objects::nonNull).toList();
    }

    /** What still has to be authored before the lobby deals this map. */
    public List<String> setupIssues() {
        List<String> issues = new ArrayList<>();
        if (this.source.isBlank()) {
            issues.add("no classified source (run /b4c arena classify)");
        }
        if (this.world.isBlank()) {
            issues.add("no world folder (run /b4c arena classify)");
        }
        if (this.hostage == null) {
            issues.add("no hostage spawn (run /b4c arena setspawn hostage)");
        }
        if (this.extraction == null) {
            issues.add("no extraction point (run /b4c arena setspawn extraction)");
        }
        if (this.alphaSpawns.isEmpty()) {
            issues.add("no attacker spawn (run /b4c arena setspawn attackers)");
        }
        if (this.bravoSpawns.isEmpty()) {
            issues.add("no defender spawn (run /b4c arena setspawn defenders)");
        }
        if (this.borderRadius <= 0.0D) {
            issues.add("no world border (run /b4c arena setworldborder)");
        }
        if (introPoints().size() < 2) {
            issues.add("fewer than two intro positions (use /b4c arena intro pos 1 and 2)");
        }
        return issues;
    }

    /** A checked arena whose mandatory points are present. */
    public boolean isReady() {
        return this.checked && isPlayable();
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
        // A tight six-seat row, not a cluster: the reference (f0108) lines the
        // winners shoulder to shoulder in one block pitch so the camera can
        // frame the whole row chest-high from just in front of it.
        int[] dx = {-3, -2, -1, 0, 1, 2};
        int slot = Math.floorMod(index, dx.length);
        return podium().offset(dx[slot], 2, 1);
    }

    /**
     * The one stage footprint under the six seats. The controller builds exactly
     * these blocks and its seats are checked against this same footprint.
     */
    public PodiumStage podiumStage() {
        ArenaPoint base = podium();
        return new PodiumStage(
                podiumSlot(0).x() - 1,
                podiumSlot(5).x() + 1,
                base.y() + 1,
                base.z() - 1,
                base.z() + 3);
    }

    /** Floor bounds of the built podium; the seat row stands one block above. */
    public record PodiumStage(int minX, int maxX, int floorY, int minZ, int maxZ) {
        public int standingY() {
            return floorY + 1;
        }
    }

    /** One layout object owns the quartz footprint and the six seat points. */
    public PodiumLayout podiumLayout() {
        return new PodiumLayout(podiumStage(), podiumSeats());
    }

    /** The built celebration surface and the seat entities it supports. */
    public record PodiumLayout(PodiumStage stage, java.util.List<ArenaPoint> seats) {
    }

    /** The six built seat points the celebration teleports human and bot entities to. */
    public java.util.List<ArenaPoint> podiumSeats() {
        java.util.List<ArenaPoint> seats = new java.util.ArrayList<>(6);
        for (int i = 0; i < 6; i++) {
            seats.add(podiumSlot(i));
        }
        return java.util.List.copyOf(seats);
    }

    /**
     * The authored row in entity coordinates: the six seat points are block
     * corners, and every seated entity stands at {@code +0.5} on x and z.
     * Derived here once so the camera packet and the seats cannot drift apart.
     */
    public PodiumRow podiumRow() {
        ArenaPoint first = podiumSlot(0);
        ArenaPoint last = podiumSlot(5);
        return new PodiumRow(
                (first.x() + last.x()) / 2.0D + 0.5D,
                podium().y() + 2.0D,
                first.z() + 0.5D,
                (last.x() - first.x()) / 2.0D);
    }

    /** Centre and half-width of the six-seat celebration row, in entity space. */
    public record PodiumRow(double centerX, double centerY, double centerZ, double halfWidth) {
    }

    /** True when the points a round needs are all present. */
    public boolean isPlayable() {
        return setupIssues().isEmpty();
    }

    /** One pre-match camera pose, captured from the operator's position and look. */
    public record IntroPoint(double x, double y, double z, float yaw, float pitch) {
        public ArenaPoint point() {
            return new ArenaPoint((int) Math.floor(this.x), (int) Math.floor(this.y),
                    (int) Math.floor(this.z));
        }
    }
}
