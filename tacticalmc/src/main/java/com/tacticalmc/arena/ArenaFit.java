package com.tacticalmc.arena;

import com.tacticalmc.match.Team;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Snaps an arena's authored points onto the floors that actually exist in the
 * loaded world. The map files came from several different exports and their
 * Y coordinates drifted (a deck authored at 125, a road at 65, a mall floor at
 * -21), so an operator can run {@code /b4c arena fit <map>} and get the nearest
 * standable block under every point instead of hand-editing coordinates.
 *
 * <p>Each point is searched in its own column first, then in growing rings, and
 * the nearest standable spot wins. The border is re-centred on the fitted
 * points, and the result is validated before it is marked checked; a point with
 * no floor in range is reported and left untouched.
 */
public final class ArenaFit {
    /** What moved (one line per point) and what still blocks readiness. */
    public record Report(List<String> moves, List<String> issues) {
    }

    private ArenaFit() {
    }

    public static Report fit(MinecraftServer server, Arena arena, int radius) {
        ServerWorld world = server.getOverworld();
        List<String> moves = new ArrayList<>();

        List<ArenaPoint> alpha = fitAll(world, arena.spawns(Team.ALPHA), "attacker spawn", radius, moves);
        List<ArenaPoint> bravo = fitAll(world, arena.spawns(Team.BRAVO), "defender spawn", radius, moves);
        ArenaPoint hostage = fitPoint(world, arena.hostage(), radius, "hostage", moves);
        ArenaPoint extraction = fitPoint(world, arena.extraction(), radius, "extraction", moves);
        ArenaPoint podium = arena.podium() == null
                ? extraction
                : fitPoint(world, arena.podium(), radius, "podium", moves);
        // The first-pass floors are also the seeds for a real layout if the map
        // turns out to be fragmented; keep them before the connected snap moves
        // everything onto one (possibly tiny) region.
        List<ArenaPoint> firstPassAlpha = new ArrayList<>(alpha);
        List<ArenaPoint> firstPassBravo = new ArrayList<>(bravo);
        ArenaPoint firstPassHostage = hostage;
        ArenaPoint firstPassExtraction = extraction;
        // Keep every point on the floor that is actually connected to the attacker
        // spawn. The first pass can land a point on a balcony or in a lower room
        // that stands fine but cannot be walked to; snapping to the spawn's walkable
        // region makes the routes exist by construction instead of by luck.
        if (!alpha.isEmpty() && hostage != null) {
            List<ArenaPoint> fromSpawn = ArenaValidator.reachablePositions(world, alpha.get(0), 64);
            if (!fromSpawn.isEmpty()) {
                ArenaPoint connected = nearest(fromSpawn, hostage);
                if (!connected.equals(hostage)) {
                    moves.add("hostage " + describe(hostage) + " -> " + describe(connected)
                            + " (connected floor)");
                    hostage = connected;
                }
                List<ArenaPoint> fromHostage = ArenaValidator.reachablePositions(world, hostage, 64);
                if (!fromHostage.isEmpty()) {
                    for (int i = 1; i < alpha.size(); i++) {
                        ArenaPoint snapped = nearest(fromSpawn, alpha.get(i));
                        if (!snapped.equals(alpha.get(i))) {
                            moves.add("attacker spawn " + (i + 1) + " " + describe(alpha.get(i))
                                    + " -> " + describe(snapped) + " (connected floor)");
                            alpha.set(i, snapped);
                        }
                    }
                    for (int i = 0; i < bravo.size(); i++) {
                        ArenaPoint snapped = nearest(fromHostage, bravo.get(i));
                        if (!snapped.equals(bravo.get(i))) {
                            moves.add("defender spawn " + (i + 1) + " " + describe(bravo.get(i))
                                    + " -> " + describe(snapped) + " (connected floor)");
                            bravo.set(i, snapped);
                        }
                    }
                    ArenaPoint snappedExtraction = nearest(fromHostage, extraction);
                    if (!snappedExtraction.equals(extraction)) {
                        moves.add("extraction " + describe(extraction) + " -> "
                                + describe(snappedExtraction) + " (connected floor)");
                        extraction = snappedExtraction;
                    }
                    ArenaPoint snappedPodium = nearest(fromHostage, podium);
                    if (!snappedPodium.equals(podium)) {
                        moves.add("podium " + describe(podium) + " -> " + describe(snappedPodium)
                                + " (connected floor)");
                        podium = snappedPodium;
                    }
                }
            }
        }
        arena.spawns(Team.ALPHA, alpha).spawns(Team.BRAVO, bravo)
                .hostage(hostage).extraction(extraction).podium(podium);

        // A map whose floor is fragmented can still pass point-by-point and then
        // fail as an arena: eight players stacked on one balcony, the hostage in
        // the defenders' lap. When the spread is collapsed or a route is missing,
        // lay the round out properly on the largest walkable floor instead.
        boolean degenerate = spread(alpha, bravo) < 16.0D
                || nearestDistance(alpha, hostage) < 8.0D;
        List<String> preIssues = new ArrayList<>(arena.setupIssues());
        if (preIssues.isEmpty()) {
            preIssues.addAll(ArenaValidator.validate(world, arena));
        }
        boolean brokenRoute = preIssues.stream().anyMatch(issue -> issue.contains("not reachable"));
        if ((degenerate || brokenRoute) && hostage != null) {
            List<ArenaPoint> seeds = new ArrayList<>(firstPassAlpha);
            seeds.addAll(firstPassBravo);
            if (firstPassHostage != null) {
                seeds.add(firstPassHostage);
            }
            // The authored Y can be a cave under the map (the mall sits far above
            // -21). Try every standable layer of the key columns, not just the
            // nearest one, so the largest real floor wins over the nearest pocket.
            List<ArenaPoint> columns = new ArrayList<>();
            columns.add(arena.center());
            columns.add(firstPassHostage);
            columns.add(firstPassExtraction);
            columns.add(firstPassAlpha.isEmpty() ? null : firstPassAlpha.get(0));
            for (ArenaPoint column : columns) {
                if (column != null) {
                    seeds.addAll(standableLayers(world, column));
                }
            }
            List<ArenaPoint> region = largestRegion(world, seeds);
            moves.add("largest connected floor: " + region.size() + " standable blocks");
            if (region.size() >= 200) {
                Layout layout = layOut(region);
                alpha = new ArrayList<>(layout.alpha());
                bravo = new ArrayList<>(layout.bravo());
                hostage = layout.hostage();
                extraction = layout.extraction();
                podium = layout.podium();
                arena.spawns(Team.ALPHA, alpha).spawns(Team.BRAVO, bravo)
                        .hostage(hostage).extraction(extraction).podium(podium);
                moves.add("arena rebuilt on the largest connected floor (" + region.size()
                        + " standable blocks): hostage " + describe(hostage)
                        + ", extraction " + describe(extraction));
            }
        }

        List<ArenaPoint> all = new ArrayList<>(alpha);
        all.addAll(bravo);
        if (hostage != null) {
            all.add(hostage);
        }
        if (extraction != null) {
            all.add(extraction);
        }
        if (!all.isEmpty()) {
            long sumX = 0;
            long sumZ = 0;
            int floor = Integer.MAX_VALUE;
            for (ArenaPoint point : all) {
                sumX += point.x();
                sumZ += point.z();
                floor = Math.min(floor, point.y());
            }
            int centerX = (int) Math.round((double) sumX / all.size());
            int centerZ = (int) Math.round((double) sumZ / all.size());
            double farthest = 0.0D;
            for (ArenaPoint point : all) {
                farthest = Math.max(farthest, Math.hypot(point.x() - centerX, point.z() - centerZ));
            }
            arena.center(new ArenaPoint(centerX, floor, centerZ));
            double needed = Math.max(64.0D, Math.ceil(farthest) + 12.0D);
            if (arena.borderRadius() <= 0.0D || arena.borderRadius() < needed) {
                arena.borderRadius(needed);
            }
        }

        arena.checked(false);
        List<String> issues = new ArrayList<>(arena.setupIssues());
        if (issues.isEmpty()) {
            issues.addAll(ArenaValidator.validate(world, arena));
        }
        arena.checked(issues.isEmpty());
        if (!ArenaIO.save(arena)) {
            issues.add("the fitted arena could not be saved");
        }
        return new Report(List.copyOf(moves), List.copyOf(issues));
    }

    private static List<ArenaPoint> fitAll(ServerWorld world, List<ArenaPoint> points, String label,
                                           int radius, List<String> moves) {
        List<ArenaPoint> fitted = new ArrayList<>(points.size());
        for (int i = 0; i < points.size(); i++) {
            fitted.add(fitPoint(world, points.get(i), radius, label + " " + (i + 1), moves));
        }
        return fitted;
    }

    /** Nearest standable block to {@code authored}, searching its column then rings. */
    private static ArenaPoint fitPoint(ServerWorld world, ArenaPoint authored, int radius,
                                       String label, List<String> moves) {
        if (authored == null) {
            moves.add(label + ": missing");
            return null;
        }
        int minY = world.getBottomY() + 1;
        int maxY = world.getTopY() - 2;
        ArenaPoint best = null;
        long bestScore = Long.MAX_VALUE;
        // Scan every ring, not just the first one with a floor: a roof above the
        // authored point is often closer than the deck beside it, and the deck is
        // the walkable answer. A floor above the authored Y costs extra so a
        // raised block does not win over the floor a player would stand on.
        for (int ring = 0; ring <= radius; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    int x = authored.x() + dx;
                    int z = authored.z() + dz;
                    for (int y = minY; y <= maxY; y++) {
                        if (ArenaValidator.standProblem(world, new ArenaPoint(x, y, z)) != null) {
                            continue;
                        }
                        long dy = y - authored.y();
                        long score = (long) dx * dx + (long) dz * dz + dy * dy
                                + (dy > 0 ? 2L * dy : 0L);
                        if (score < bestScore) {
                            bestScore = score;
                            best = new ArenaPoint(x, y, z);
                        }
                    }
                }
            }
        }
        if (best == null) {
            moves.add(label + ": no standable floor within " + radius + " blocks of "
                    + describe(authored));
            return authored;
        }
        if (!best.equals(authored)) {
            moves.add(label + " " + describe(authored) + " -> " + describe(best));
        }
        return best;
    }

    /**
     * Up to four standable layers in one column: lowest, highest, middle and the
     * one nearest the authored Y. A map built above its old marker is found even
     * when the exact authored Y is underground.
     */
    private static List<ArenaPoint> standableLayers(ServerWorld world, ArenaPoint column) {
        List<Integer> levels = new ArrayList<>();
        for (int y = world.getBottomY() + 1; y < world.getTopY() - 1; y++) {
            if (ArenaValidator.standProblem(world, new ArenaPoint(column.x(), y, column.z())) == null) {
                levels.add(y);
            }
        }
        if (levels.isEmpty()) {
            return List.of();
        }
        Set<Integer> picked = new java.util.LinkedHashSet<>();
        picked.add(levels.get(0));
        picked.add(levels.get(levels.size() - 1));
        picked.add(levels.get(levels.size() / 2));
        int nearest = levels.get(0);
        for (int level : levels) {
            if (Math.abs(level - column.y()) < Math.abs(nearest - column.y())) {
                nearest = level;
            }
        }
        picked.add(nearest);
        List<ArenaPoint> points = new ArrayList<>(picked.size());
        for (int level : picked) {
            points.add(new ArenaPoint(column.x(), level, column.z()));
        }
        return points;
    }

    /** The largest walkable region around any of {@code seeds}, bounded per seed. */
    private static List<ArenaPoint> largestRegion(ServerWorld world, List<ArenaPoint> seeds) {
        List<ArenaPoint> best = List.of();
        for (ArenaPoint seed : seeds) {
            if (seed == null) {
                continue;
            }
            List<ArenaPoint> region = ArenaValidator.reachablePositions(world, seed, 64);
            if (region.size() > best.size()) {
                best = region;
            }
        }
        return best;
    }

    /** A full round laid out on one connected floor: ring spawns, hostage, extraction. */
    private static Layout layOut(List<ArenaPoint> region) {
        long sumX = 0;
        long sumY = 0;
        long sumZ = 0;
        for (ArenaPoint point : region) {
            sumX += point.x();
            sumY += point.y();
            sumZ += point.z();
        }
        int count = region.size();
        ArenaPoint centroid = new ArenaPoint((int) (sumX / count), (int) (sumY / count), (int) (sumZ / count));
        ArenaPoint hostage = nearest(region, centroid);
        ArenaPoint extraction = farthest(region, hostage, 48.0D);
        double dx = extraction.x() - hostage.x();
        double dz = extraction.z() - hostage.z();
        double length = Math.hypot(dx, dz);
        if (length < 0.001D) {
            dx = 0.0D;
            dz = 1.0D;
            length = 1.0D;
        }
        double unitX = dx / length;
        double unitZ = dz / length;
        Set<String> used = new HashSet<>();
        used.add(key(hostage));
        used.add(key(extraction));
        // Attackers come from the far side of the floor; defenders start around
        // the hostage on the extraction side. Both rings are walkable positions.
        List<ArenaPoint> alpha = ring(region, hostage, 14.0D, -unitX, -unitZ, 6, used);
        List<ArenaPoint> bravo = ring(region, hostage, 8.0D, unitX, unitZ, 6, used);
        ArenaPoint podium = nearest(region, extraction);
        return new Layout(alpha, bravo, hostage, extraction, podium);
    }

    /** Six region positions nearest the ideal arc of {@code radius} around a direction. */
    private static List<ArenaPoint> ring(List<ArenaPoint> region, ArenaPoint center, double radius,
                                         double dx, double dz, int count, Set<String> used) {
        List<ArenaPoint> points = new ArrayList<>(count);
        double base = Math.atan2(dx, dz);
        for (int i = 0; i < count; i++) {
            double angle = base + (i - (count - 1) / 2.0D) * (Math.PI / 4.0D);
            double idealX = center.x() + Math.sin(angle) * radius;
            double idealZ = center.z() + Math.cos(angle) * radius;
            ArenaPoint best = null;
            double bestScore = Double.MAX_VALUE;
            for (ArenaPoint point : region) {
                if (used.contains(key(point))) {
                    continue;
                }
                double ox = point.x() - idealX;
                double oz = point.z() - idealZ;
                double oy = point.y() - center.y();
                double score = ox * ox + oz * oz + 0.5D * oy * oy;
                if (score < bestScore) {
                    bestScore = score;
                    best = point;
                }
            }
            if (best == null) {
                best = center;
            }
            used.add(key(best));
            points.add(best);
        }
        return points;
    }

    /** Farthest region position from {@code from} within {@code max}, or the farthest at all. */
    private static ArenaPoint farthest(List<ArenaPoint> region, ArenaPoint from, double max) {
        ArenaPoint best = from;
        double bestDistance = -1.0D;
        for (ArenaPoint point : region) {
            double distance = point.distance(from);
            if (distance <= max && distance > bestDistance) {
                bestDistance = distance;
                best = point;
            }
        }
        if (bestDistance < 8.0D) {
            for (ArenaPoint point : region) {
                double distance = point.distance(from);
                if (distance > bestDistance) {
                    bestDistance = distance;
                    best = point;
                }
            }
        }
        return best;
    }

    private static String key(ArenaPoint point) {
        return point.x() + ":" + point.y() + ":" + point.z();
    }

    /** Largest distance between any two spawn points, the spread a real round needs. */
    private static double spread(List<ArenaPoint> alpha, List<ArenaPoint> bravo) {
        List<ArenaPoint> all = new ArrayList<>(alpha);
        all.addAll(bravo);
        double spread = 0.0D;
        for (int i = 0; i < all.size(); i++) {
            for (int j = i + 1; j < all.size(); j++) {
                spread = Math.max(spread, all.get(i).distance(all.get(j)));
            }
        }
        return spread;
    }

    /** Distance from the hostage to the closest attacker spawn. */
    private static double nearestDistance(List<ArenaPoint> alpha, ArenaPoint hostage) {
        if (hostage == null) {
            return 0.0D;
        }
        double nearest = Double.MAX_VALUE;
        for (ArenaPoint point : alpha) {
            nearest = Math.min(nearest, point.distance(hostage));
        }
        return nearest == Double.MAX_VALUE ? 0.0D : nearest;
    }

    /** What {@link #layOut} produced. */
    private record Layout(List<ArenaPoint> alpha, List<ArenaPoint> bravo,
                          ArenaPoint hostage, ArenaPoint extraction, ArenaPoint podium) {
    }

    /** The position in {@code region} closest to {@code target} (3D distance). */
    private static ArenaPoint nearest(List<ArenaPoint> region, ArenaPoint target) {
        ArenaPoint best = target;
        double bestDistance = Double.MAX_VALUE;
        for (ArenaPoint point : region) {
            double dx = point.x() - target.x();
            double dy = point.y() - target.y();
            double dz = point.z() - target.z();
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = point;
            }
        }
        return best;
    }

    private static String describe(ArenaPoint point) {
        return "(" + point.x() + "," + point.y() + "," + point.z() + ")";
    }
}
