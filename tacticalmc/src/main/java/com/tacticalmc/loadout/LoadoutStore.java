package com.tacticalmc.loadout;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The kit each player picked, kept on the server for the length of the session
 * so a player respawning in the next round gets the same class and the loadout
 * screen can show the last choice.
 *
 * <p>A choice is the class plus the primary and secondary item ids the player
 * picked in the loadout screen. A blank slot means "the class's own weapon", so
 * a player who never opened the screen still gets a complete kit and a class
 * switch never leaves a weapon behind from the old kit.
 *
 * <p>Nothing is persisted: a fresh session starts everyone on Assault, which is
 * also the fallback for a player who never opened the loadout screen.
 */
public final class LoadoutStore {
    public static final GameClass DEFAULT = GameClass.ASSAULT;

    /** What one player picked: a class and, optionally, its two gun slots. */
    public record Choice(String classId, String primaryId, String secondaryId) {
        public Choice {
            classId = normalize(classId);
            primaryId = normalize(primaryId);
            secondaryId = normalize(secondaryId);
        }

        private static String normalize(String value) {
            return value == null ? "" : value.trim();
        }
    }

    private static final Map<UUID, Choice> CHOSEN = new ConcurrentHashMap<>();

    /** The player's kit, or {@link #DEFAULT} when they have not picked one. */
    public static GameClass get(UUID playerId) {
        return get(playerId, DEFAULT);
    }

    public static GameClass get(UUID playerId, GameClass fallback) {
        Choice chosen = playerId == null ? null : CHOSEN.get(playerId);
        if (chosen == null || chosen.classId().isBlank()) {
            return fallback == null ? DEFAULT : fallback;
        }
        return GameClass.byId(chosen.classId());
    }

    /** The player's whole choice; blank slots mean the class's own weapons. */
    public static Choice choice(UUID playerId) {
        return choice(playerId, DEFAULT);
    }

    /**
     * The stored choice when it belongs to {@code fallback}'s class, otherwise
     * that class's defaults. Slots are never carried across a class change: a
     * shotgun picked as Heavy must not follow the player to Sniper.
     */
    public static Choice choice(UUID playerId, GameClass fallback) {
        GameClass base = fallback == null ? DEFAULT : fallback;
        Choice chosen = playerId == null ? null : CHOSEN.get(playerId);
        if (chosen == null || !chosen.classId().equalsIgnoreCase(base.id())) {
            return new Choice(base.id(), "", "");
        }
        return chosen;
    }

    /** Stores a class on its own, clearing any slot picks back to its defaults. */
    public static void set(UUID playerId, GameClass gameClass) {
        select(playerId, (gameClass == null ? DEFAULT : gameClass).id(), "", "");
    }

    /**
     * Stores a full choice. Ids are kept as given; {@link LoadoutService} falls
     * back to the class default for a slot it cannot resolve, and the server
     * validates them before calling this.
     */
    public static void select(UUID playerId, String classId, String primaryId, String secondaryId) {
        if (playerId == null) {
            return;
        }
        GameClass gameClass = GameClass.byId(classId);
        CHOSEN.put(playerId, new Choice(gameClass.id(), primaryId, secondaryId));
    }

    public static boolean has(UUID playerId) {
        return playerId != null && CHOSEN.containsKey(playerId);
    }

    /** Forgets one player, for example after a disconnect from the lobby. */
    public static void remove(UUID playerId) {
        if (playerId != null) {
            CHOSEN.remove(playerId);
        }
    }

    /** Forgets every choice. Picks survive a match end on purpose, so keep this
     * for a hard reset rather than the normal round loop. */
    public static void clear() {
        CHOSEN.clear();
    }

    public static int size() {
        return CHOSEN.size();
    }

    private LoadoutStore() {
    }
}
