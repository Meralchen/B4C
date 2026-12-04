package com.tacticalmc.match;

import com.tacticalmc.arena.Arena;
import com.tacticalmc.arena.ArenaPoint;

import java.util.List;

/**
 * The complete celebration operation: build the quartz, seat the winning side,
 * remove the losing side, set the podium camera and report the phase. The port
 * is the only thing that touches a world or an entity, so the same run can be
 * replayed by a recording test.
 */
public final class CelebrationRun {
    public record Actor(String key, String name, Team team, boolean human) {
    }

    public interface Port {
        void writeBlock(PodiumStageBuilder.Position pos, PodiumStageBuilder.Kind kind);

        void seat(Actor actor, ArenaPoint point, boolean tagVisible);

        void spectator(Actor actor, ArenaPoint point);

        void discard(Actor actor);

        void camera(Arena.PodiumRow row);

        void phase(String phase);
    }

    private CelebrationRun() {
    }

    public static void run(Arena.PodiumLayout layout, Arena.PodiumRow row, ArenaPoint spectator,
                           Team winner, List<Actor> actors, MatchState state, Port port) {
        PodiumStageBuilder.build(layout.stage(), port::writeBlock);
        int slot = 0;
        for (Actor actor : actors) {
            if (actor.team() != winner) {
                if (actor.human()) {
                    port.spectator(actor, spectator);
                } else {
                    port.discard(actor);
                }
                continue;
            }
            if (slot >= layout.seats().size()) {
                port.discard(actor);
                continue;
            }
            port.seat(actor, layout.seats().get(lineupSlot(slot++)), true);
        }
        port.camera(row);
        if (!state.enterCelebration()) {
            throw new IllegalStateException("celebration run cannot enter CELEBRATION from " + state.phase());
        }
        port.phase("CELEBRATION");
    }

    private static int lineupSlot(int seat) {
        int[] order = {2, 3, 1, 4, 0, 5};
        return order[Math.floorMod(seat, order.length)];
    }
}
