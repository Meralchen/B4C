package com.tacticalmc.arena;

import com.tacticalmc.match.BotLifecycle;
import com.tacticalmc.match.CelebrationRun;
import com.tacticalmc.match.MatchPhase;
import com.tacticalmc.match.MatchState;
import com.tacticalmc.match.PodiumStageBuilder;
import com.tacticalmc.match.Team;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PodiumSeatStageTest {
    private record Seated(CelebrationRun.Actor actor, ArenaPoint point, boolean tagVisible) {
    }

    private static final class Body implements BotLifecycle.Handle {
        boolean alive = true;
        int discards;

        @Override
        public boolean alive() {
            return alive;
        }

        @Override
        public void discard() {
            discards++;
            alive = false;
        }
    }

    @Test
    void aBotBodyIsDiscardedExactlyOnceAndIsNoLongerAlive() {
        Body body = new Body();
        assertTrue(BotLifecycle.discard(body));
        assertFalse(BotLifecycle.discard(body));
        assertEquals(1, body.discards, "a body must be discarded exactly once");
        assertFalse(body.alive(), "a discarded loser must not remain alive");
    }

    @Test
    void theRealStateOwnerReachesCelebrationOnlyAfterMapIntroAndRoundEnd() {
        MatchState state = new MatchState();
        List<MatchPhase> seen = new ArrayList<>();
        state.setListener((from, to, s) -> seen.add(to));
        state.start("match", "house");
        assertTrue(state.advancePhase()); // MAP_INTRO
        assertTrue(state.advancePhase()); // LOADOUT
        assertTrue(state.advancePhase()); // LIVE
        assertEquals(MatchPhase.LIVE, state.phase());
        assertTrue(state.endRound(Team.ALPHA, "HOSTAGE RESCUED"));
        assertTrue(state.advancePhase()); // ROUND_END -> LOADOUT
        assertTrue(state.advancePhase()); // LOADOUT -> LIVE
        assertEquals(MatchPhase.LIVE, state.phase());
        assertTrue(state.endRound(Team.ALPHA, "HOSTAGE RESCUED"));
        assertEquals(MatchPhase.ROUND_END, state.phase());
        assertTrue(state.advancePhase()); // MATCH_END
        assertTrue(state.advancePhase()); // CELEBRATION

        assertEquals(1, seen.stream().filter(phase -> phase == MatchPhase.CELEBRATION).count(),
                "celebration phase must fire exactly once");
        assertTrue(seen.contains(MatchPhase.MAP_INTRO), "MAP_INTRO was lost");
        assertTrue(seen.contains(MatchPhase.ROUND_END), "ROUND_END was lost");
    }

    private static MatchState atMatchEnd(List<MatchPhase> transitions) {
        MatchState state = new MatchState();
        state.setListener((from, to, s) -> transitions.add(to));
        state.start("match", "house");
        state.advancePhase(); // MAP_INTRO
        state.advancePhase(); // LOADOUT
        state.advancePhase(); // LIVE
        state.endRound(Team.ALPHA, "HOSTAGE RESCUED");
        state.advancePhase(); // LOADOUT
        state.advancePhase(); // LIVE
        state.endRound(Team.ALPHA, "HOSTAGE RESCUED");
        state.advancePhase(); // MATCH_END
        assertEquals(MatchPhase.MATCH_END, state.phase());
        return state;
    }

    @Test
    void theCelebrationRunSeatsTheWinningSideOnRecordedQuartz() {
        Arena arena = new Arena("test", "Test", Arena.MODE_HOSTAGE_RESCUE)
                .podium(new ArenaPoint(10, 64, 20));
        Arena.PodiumLayout layout = arena.podiumLayout();

        List<CelebrationRun.Actor> actors = new ArrayList<>();
        actors.add(new CelebrationRun.Actor("player:one", "PlayerOne", Team.ALPHA, true));
        for (int i = 0; i < 5; i++) {
            actors.add(new CelebrationRun.Actor("bot:a" + i, "AlphaBot" + i, Team.ALPHA, false));
        }
        actors.add(new CelebrationRun.Actor("player:two", "PlayerTwo", Team.BRAVO, true));
        for (int i = 0; i < 5; i++) {
            actors.add(new CelebrationRun.Actor("bot:b" + i, "BravoBot" + i, Team.BRAVO, false));
        }

        Map<PodiumStageBuilder.Position, PodiumStageBuilder.Kind> writes = new LinkedHashMap<>();
        List<Seated> seated = new ArrayList<>();
        List<Seated> spectators = new ArrayList<>();
        List<CelebrationRun.Actor> discarded = new ArrayList<>();
        Map<String, Body> bodies = new LinkedHashMap<>();
        for (int i = 0; i < 5; i++) {
            bodies.put("bot:b" + i, new Body());
        }
        List<Arena.PodiumRow> cameras = new ArrayList<>();
        List<String> phases = new ArrayList<>();
        List<MatchPhase> transitions = new ArrayList<>();
        MatchState state = atMatchEnd(transitions);
        CelebrationRun.Port port = new CelebrationRun.Port() {
                    @Override
                    public void writeBlock(PodiumStageBuilder.Position pos, PodiumStageBuilder.Kind kind) {
                        writes.put(pos, kind);
                    }

                    @Override
                    public void seat(CelebrationRun.Actor actor, ArenaPoint point, boolean tagVisible) {
                        seated.add(new Seated(actor, point, tagVisible));
                    }

                    @Override
                    public void spectator(CelebrationRun.Actor actor, ArenaPoint point) {
                        assertEquals("player:two", actor.key());
                        spectators.add(new Seated(actor, point, false));
                    }

                    @Override
                    public void discard(CelebrationRun.Actor actor) {
                        assertFalse(actor.team() == Team.ALPHA, "winner discarded: " + actor);
                        BotLifecycle.discard(bodies.get(actor.key()));
                        discarded.add(actor);
                    }

                    @Override
                    public void camera(Arena.PodiumRow row) {
                        cameras.add(row);
                    }

                    @Override
                    public void phase(String phase) {
                        phases.add(phase);
                    }
                };
        state.onCelebration(() -> CelebrationRun.run(layout, arena.podiumRow(),
                arena.spectatorPoint(), Team.ALPHA, actors, state, port));
        assertTrue(state.advancePhase(), "MATCH_END gate must advance through the celebration");

        assertEquals(6, seated.size(), "exactly six winners seated");
        assertEquals(6, seated.stream().map(s -> s.point()).distinct().count(),
                "each winner has a distinct seat");
        for (Seated seat : seated) {
            assertTrue(seat.actor().team() == Team.ALPHA, "loser seated: " + seat.actor());
            assertTrue(seat.tagVisible(), "winner tag not visible: " + seat.actor().name());
            PodiumStageBuilder.Position floor = writes.entrySet().stream()
                    .filter(entry -> entry.getValue() == PodiumStageBuilder.Kind.QUARTZ)
                    .map(Map.Entry::getKey)
                    .filter(pos -> pos.x() == seat.point().x() && pos.z() == seat.point().z())
                    .findFirst().orElseThrow();
            assertEquals(floor.y() + 1, seat.point().y(),
                    "winner is not directly above recorded quartz: " + seat.actor().name());
        }

        assertEquals(1, spectators.size(), "the losing human must be moved once");
        assertEquals(5, discarded.size(), "the five losing bots must be discarded once");
        assertTrue(bodies.values().stream().allMatch(body -> body.discards == 1 && !body.alive),
                "a losing bot body was not discarded exactly once or remained alive");
        String losingHuman = spectators.get(0).actor().key();
        assertEquals("player:two", losingHuman);
        assertTrue(seated.stream().noneMatch(s -> s.actor().key().equals(losingHuman)));
        ArenaPoint spectator = spectators.get(0).point();
        assertTrue(writes.keySet().stream().noneMatch(pos -> pos.x() == spectator.x()
                        && pos.z() == spectator.z()),
                "losing human stands inside the recorded stage footprint: " + spectator);

        assertEquals(1, cameras.size(), "the winning-podium camera must be selected once");
        assertEquals(arena.podiumRow(), cameras.get(0));
        assertEquals(List.of("CELEBRATION"), phases, "exactly one celebration phase report");
        assertEquals(MatchPhase.CELEBRATION, state.phase(),
                "the celebration run moved the real MatchState");
        assertEquals(1, transitions.stream().filter(phase -> phase == MatchPhase.CELEBRATION).count(),
                "the real state owner fired CELEBRATION exactly once");
        assertTrue(transitions.contains(MatchPhase.MAP_INTRO), "MAP_INTRO was lost in the same run");
        assertTrue(transitions.contains(MatchPhase.ROUND_END), "ROUND_END was lost in the same run");
    }
}
