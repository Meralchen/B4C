package com.tacticalmc.loadout;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The kit each player picked, kept on the server for the length of the session
 * so a player respawning in the next round gets the same class and the loadout
 * screen can show the last choice.
 *
 * <p>Nothing is persisted: a fresh session starts everyone on Assault, which is
 * also the fallback for a player who never opened the loadout screen.
 */
public final class LoadoutStore {
    public static final GameClass DEFAULT = GameClass.ASSAULT;

    private static final Map<UUID, GameClass> CHOSEN = new ConcurrentHashMap<>();

    /** The player's kit, or {@link #DEFAULT} when they have not picked one. */
    public static GameClass get(UUID playerId) {
        return get(playerId, DEFAULT);
    }

    public static GameClass get(UUID playerId, GameClass fallback) {
        GameClass chosen = playerId == null ? null : CHOSEN.get(playerId);
        return chosen != null ? chosen : (fallback == null ? DEFAULT : fallback);
    }

    public static void set(UUID playerId, GameClass gameClass) {
        if (playerId == null) {
            return;
        }
        CHOSEN.put(playerId, gameClass == null ? DEFAULT : gameClass);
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

    /** Forgets every choice; the server calls this when a match ends. */
    public static void clear() {
        CHOSEN.clear();
    }

    public static int size() {
        return CHOSEN.size();
    }

    private LoadoutStore() {
    }
}
