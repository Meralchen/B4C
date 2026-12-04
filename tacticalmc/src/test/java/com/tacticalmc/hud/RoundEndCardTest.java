package com.tacticalmc.hud;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the round-end card: the two white lines the reference footage shows, the
 * small scoreline the brief adds, and the fade-only animation. Remove the card's
 * render call or one of its lines, or change the measured layout, and one of
 * these checks fails.
 */
class RoundEndCardTest {

    private static final class Recorder implements RoundEndCard.Painter {
        private final List<String> texts = new ArrayList<>();
        private final List<Float> ys = new ArrayList<>();
        private final List<Float> centres = new ArrayList<>();
        private final List<Float> scales = new ArrayList<>();
        private final List<Integer> colours = new ArrayList<>();

        @Override
        public void textCentered(String text, float centreX, float y, float scale, int argb) {
            this.texts.add(text);
            this.centres.add(centreX);
            this.ys.add(y);
            this.scales.add(scale);
            this.colours.add(argb);
        }

        private int indexOf(String text) {
            return this.texts.indexOf(text);
        }
    }

    private static RoundEndCard.View held(String localTeam, String winner, String reason,
                                          int alpha, int bravo, int round) {
        return RoundEndCard.view(localTeam, winner, reason, alpha, bravo, round, 20);
    }

    @Test
    void theCardDrawsTheReferenceTitleReasonAndTheBriefScoreline() {
        RoundEndCard.View view = held("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 2);
        assertEquals("Round Won", view.title());
        assertEquals("Hostage Rescued", view.reason());
        assertEquals("2 \u2014 0", view.scoreline());
        assertEquals("Round 2", view.roundLabel());

        Recorder recorder = new Recorder();
        RoundEndCard.render(recorder, view);

        assertEquals(3, recorder.texts.size(), "title, reason and the scoreline line");
        assertTrue(recorder.texts.contains("Round Won"), "title");
        assertTrue(recorder.texts.contains("Hostage Rescued"), "reason");
        assertTrue(recorder.texts.contains("2 \u2014 0   //   Round 2"), "scoreline and round");

        assertEquals(RoundEndCard.TITLE_Y, recorder.ys.get(recorder.indexOf("Round Won")), 0.01F);
        assertEquals(RoundEndCard.REASON_Y, recorder.ys.get(recorder.indexOf("Hostage Rescued")), 0.01F);
        assertEquals(RoundEndCard.DETAIL_Y,
                recorder.ys.get(recorder.indexOf("2 \u2014 0   //   Round 2")), 0.01F);
        for (float centre : recorder.centres) {
            assertEquals(RoundEndCard.CENTRE_X, centre, 0.01F);
        }
        assertEquals(RoundEndCard.TITLE_SCALE, recorder.scales.get(recorder.indexOf("Round Won")), 0.01F);
        assertEquals(RoundEndCard.TEXT, recorder.colours.get(recorder.indexOf("Round Won")));
        assertEquals(RoundEndCard.DETAIL,
                recorder.colours.get(recorder.indexOf("2 \u2014 0   //   Round 2")));
    }

    @Test
    void aLostRoundReadsRoundLost() {
        RoundEndCard.View view = held("ALPHA", "BRAVO", "TIME EXPIRED", 0, 1, 1);
        assertEquals("Round Lost", view.title());
        assertEquals("Time Expired", view.reason());
        Recorder recorder = new Recorder();
        RoundEndCard.render(recorder, view);
        assertTrue(recorder.texts.contains("Round Lost"));
        assertTrue(recorder.texts.contains("Time Expired"));
    }

    @Test
    void aRoundWithNoSideStillDrawsAReadableCard() {
        RoundEndCard.View view = held("SPECTATOR", "ALPHA", "HOSTAGE RESCUED", 2, 0, 3);
        assertEquals("Round Over", view.title());
        Recorder recorder = new Recorder();
        RoundEndCard.render(recorder, view);
        assertTrue(recorder.texts.contains("Round Over"));
        assertTrue(recorder.texts.contains("2 \u2014 0   //   Round 3"));
    }

    @Test
    void theCardFadesInHoldsAndFadesOutWithoutMoving() {
        RoundEndCard.View first = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1, 0);
        assertFalse(first.visible(), "nothing on the first frame");

        RoundEndCard.View entering = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1,
                RoundEndCard.ENTRANCE_TICKS / 2);
        assertTrue(entering.visible());
        assertEquals(0.5F, entering.alpha(), 0.01F);

        RoundEndCard.View holding = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1, 20);
        assertEquals(1.0F, holding.alpha(), 0.01F);
        assertTrue(holding.visible());

        int beforeExit = RoundEndCard.ROUND_END_TICKS - RoundEndCard.EXIT_TICKS / 2;
        RoundEndCard.View leaving = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1,
                beforeExit);
        assertTrue(leaving.visible());
        assertEquals(0.5F, leaving.alpha(), 0.01F);

        RoundEndCard.View gone = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1,
                RoundEndCard.ROUND_END_TICKS);
        assertFalse(gone.visible(), "nothing left when the window closes");
        Recorder recorder = new Recorder();
        RoundEndCard.render(recorder, gone);
        assertEquals(0, recorder.texts.size(), "an invisible card draws nothing");
    }

    @Test
    void hudStateCountsTheRoundEndWindow() {
        HudState hud = new HudState();
        assertEquals(-1, hud.roundEndTicks());
        hud.matchPhase("ROUND_END");
        assertEquals(0, hud.roundEndTicks());
        hud.advance();
        hud.advance();
        assertEquals(2, hud.roundEndTicks());
        hud.matchPhase("LOADOUT");
        assertEquals(-1, hud.roundEndTicks());
        hud.matchPhase("ROUND_END");
        for (int i = 0; i < 200; i++) {
            hud.advance();
        }
        assertEquals(RoundEndCard.ROUND_END_TICKS, hud.roundEndTicks(),
                "the counter stops at the match phase's window");
        assertEquals(140, RoundEndCard.ROUND_END_TICKS, "the phase lasts 7 s");
    }
}
