package com.tacticalmc.match;

import com.tacticalmc.config.ModConfigs;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits players into sides by join order. The matchmaking coordinator already
 * alternates {@code ATTACKERS}/{@code DEFENDERS} while queueing, so a ticket
 * carries its side; this class is the server-side rule for the paths that only
 * have an order — a direct join, a reconnect, a test with two players.
 *
 * <p>Even slots attack, odd slots defend, six a side, so the first player of a
 * pair always takes the blue side.
 */
public final class SideAssigner {
    /** Players per side, from the config's team size. */
    public static final int TEAM_SIZE = ModConfigs.Config.TEAM_SIZE;
    /** Total players in a full match. */
    public static final int MAX_SLOTS = ModConfigs.Config.MAX_PLAYERS;

    /** Side for a zero-based join slot. */
    public static Team teamForSlot(int slot) {
        return Math.floorMod(slot, 2) == 0 ? Team.ALPHA : Team.BRAVO;
    }

    /** Join slot for the {@code index}-th player of {@code team}. */
    public static int slotFor(Team team, int index) {
        int safeIndex = Math.max(0, index);
        return safeIndex * 2 + (team == Team.BRAVO ? 1 : 0);
    }

    /** The sides for the first {@code count} join slots. */
    public static List<Team> forSlots(int count) {
        List<Team> teams = new ArrayList<>(Math.max(0, count));
        for (int slot = 0; slot < count; slot++) {
            teams.add(teamForSlot(slot));
        }
        return teams;
    }

    /** How many of the first {@code count} slots end up on {@code team}. */
    public static int size(Team team, int count) {
        if (count <= 0) {
            return 0;
        }
        int half = count / 2;
        return team == Team.ALPHA ? half + count % 2 : half;
    }

    /** A match needs at least one player a side and at most twelve. */
    public static boolean valid(int count) {
        return count >= 2 && count <= MAX_SLOTS;
    }

    private SideAssigner() {
    }
}
