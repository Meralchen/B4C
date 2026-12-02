package com.tacticalmc.match;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Who damaged whom, and when, for the scoreboard's assist column: the round
 * controller records every hit it accepts here and asks for the assists when a
 * victim dies. A shooter counts only while their last hit is inside the assist
 * window, the killer never assists their own kill, and zero damage is ignored.
 *
 * <p>Pure Java on purpose, so the window and the exclusions can be checked
 * without a server or a world.
 */
public final class AssistLedger {
    /** Victim -> (shooter -> last live tick that shooter hit them). */
    private final Map<UUID, Map<UUID, Integer>> hitsBy = new HashMap<>();

    /** Records an accepted hit; a hit that dealt no damage does not count. */
    public void recordHit(UUID victim, UUID shooter, float damage, int tick) {
        if (victim == null || shooter == null || shooter.equals(victim) || damage <= 0.0F) {
            return;
        }
        this.hitsBy.computeIfAbsent(victim, key -> new HashMap<>()).put(shooter, tick);
    }

    /**
     * Everyone who hit {@code victim} no more than {@code windowTicks} before
     * {@code now}, except the victim and the killer. Consumes the victim's
     * entries, because a player dies once per round.
     */
    public Set<UUID> assisters(UUID victim, UUID killer, int now, int windowTicks) {
        Set<UUID> result = new HashSet<>();
        Map<UUID, Integer> hits = victim == null ? null : this.hitsBy.remove(victim);
        if (hits == null) {
            return result;
        }
        for (Map.Entry<UUID, Integer> entry : hits.entrySet()) {
            UUID shooter = entry.getKey();
            if (shooter.equals(victim) || (killer != null && shooter.equals(killer))) {
                continue;
            }
            if (now - entry.getValue() > windowTicks) {
                continue;
            }
            result.add(shooter);
        }
        return result;
    }

    /** Drops a player as a victim and as a shooter, for a disconnect. */
    public void forget(UUID playerId) {
        if (playerId == null) {
            return;
        }
        this.hitsBy.remove(playerId);
        for (Map<UUID, Integer> hits : this.hitsBy.values()) {
            hits.remove(playerId);
        }
    }

    /** Empties the ledger for a new round or a stopped match. */
    public void clear() {
        this.hitsBy.clear();
    }
}
