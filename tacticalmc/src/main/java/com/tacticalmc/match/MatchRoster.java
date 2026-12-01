package com.tacticalmc.match;

import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Collection;
import java.util.UUID;

/**
 * What a rule needs to know about the people in a match: who is playing, which
 * side they are on and whether they are still up. The round controller owns the
 * real implementation; rules such as the hostage objective and the killstreaks
 * take this interface so they never guess at match state or hold a second copy
 * of the roster.
 */
public interface MatchRoster {
    /** Every player in the match, alive or not. */
    Collection<ServerPlayerEntity> players();

    /** The player's side, or null when they are not part of the match. */
    Team teamOf(UUID playerId);

    boolean isAlive(UUID playerId);

    /** The live player behind an id, or null when they left the server. */
    default ServerPlayerEntity player(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        for (ServerPlayerEntity player : players()) {
            if (player.getUuid().equals(playerId)) {
                return player;
            }
        }
        return null;
    }
}
