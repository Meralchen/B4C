package com.tacticalmc.hud;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the round-won card: the model the HUD draws from and the exact title,
 * reason, scoreline and round number the card must put on screen. Remove the
 * card's render call, one of its four lines, or the layout the spec fixes, and
 * one of these checks fails.
 */
class RoundEndCardTest {

    private static final class Recorder implements RoundEndCard.Painter {
        private final List<String> texts = new ArrayList<>();
        private final List<Float> ys = new ArrayList<>();
        private final List<Float> centres = new ArrayList<>();
        private final List<Integer> colours = new ArrayList<>();
        private int dims;
        private int dimColour;
        private int rules;
        private int ruleColour;

        @Override
        public void dim(int argb) {
            this.dims++;
            this.dimColour = argb;
        }

        @Override
        public void rule(float x, float y, float width, float height, int argb) {
            this.rules++;
            this.ruleColour = argb;
        }

        @Override
        public void textCentered(String text, float centreX, float y, float scale, int argb) {
            this.texts.add(text);
            this.centres.add(centreX);
            this.ys.add(y);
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
    void theCardDrawsItsTitleReasonScorelineAndRoundNumber() {
        RoundEndCard.View view = held("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 2);
        assertEquals("ROUND WON", view.title());
        assertEquals("HOSTAGE RESCUED", view.reason());
        assertEquals("2 \u2014 0", view.scoreline());
        assertEquals("ROUND 2", view.roundLabel());

        Recorder recorder = new Recorder();
        RoundEndCard.render(recorder, view);

        assertEquals(1, recorder.dims, "the card must draw its full-frame dim");
        assertEquals(1, recorder.rules, "the card must draw its rule");
        assertEquals(4, recorder.texts.size(), "title, reason, scoreline and round number");
        assertTrue(recorder.texts.contains("ROUND WON"), "title");
        assertTrue(recorder.texts.contains("HOSTAGE RESCUED"), "reason");
        assertTrue(recorder.texts.contains("2 \u2014 0"), "scoreline");
        assertTrue(recorder.texts.contains("ROUND 2"), "round number");

        assertEquals(RoundEndCard.TITLE_Y, recorder.ys.get(recorder.indexOf("ROUND WON")), 0.01F);
        assertEquals(RoundEndCard.REASON_Y, recorder.ys.get(recorder.indexOf("HOSTAGE RESCUED")), 0.01F);
        assertEquals(RoundEndCard.SCORE_Y, recorder.ys.get(recorder.indexOf("2 \u2014 0")), 0.01F);
        assertEquals(RoundEndCard.ROUND_Y, recorder.ys.get(recorder.indexOf("ROUND 2")), 0.01F);
        for (float centre : recorder.centres) {
            assertEquals(RoundEndCard.CENTRE_X, centre, 0.01F);
        }
        assertEquals(RoundEndCard.TITLE_WON, recorder.colours.get(recorder.indexOf("ROUND WON")));
        assertEquals(RoundEndCard.DIM, recorder.dimColour);
        assertEquals(RoundEndCard.RULE, recorder.ruleColour);
    }

    @Test
    void aLostRoundTurnsTheTitleRed() {
        RoundEndCard.View view = held("ALPHA", "BRAVO", "TIME EXPIRED", 0, 1, 1);
        assertEquals("ROUND LOST", view.title());
        assertEquals("TIME EXPIRED", view.reason());
        Recorder recorder = new Recorder();
        RoundEndCard.render(recorder, view);
        assertEquals(RoundEndCard.TITLE_LOST, recorder.colours.get(recorder.indexOf("ROUND LOST")));
        assertTrue(recorder.texts.contains("TIME EXPIRED"));
    }

    @Test
    void aRoundWithNoSideStillDrawsAReadableCard() {
        RoundEndCard.View view = held("SPECTATOR", "ALPHA", "HOSTAGE RESCUED", 2, 0, 3);
        assertEquals("ROUND OVER", view.title());
        Recorder recorder = new Recorder();
        RoundEndCard.render(recorder, view);
        assertEquals(RoundEndCard.TITLE_NEUTRAL, recorder.colours.get(recorder.indexOf("ROUND OVER")));
        assertTrue(recorder.texts.contains("HOSTAGE RESCUED"));
        assertTrue(recorder.texts.contains("2 \u2014 0"));
    }

    @Test
    void theCardFadesAndRisesInThenHoldsThenFadesOut() {
        RoundEndCard.View first = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1, 0);
        assertFalse(first.visible(), "nothing on the first frame");
        assertEquals(12.0F, first.rise(), 0.01F);

        RoundEndCard.View entering = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1,
                RoundEndCard.ENTRANCE_TICKS / 2);
        assertTrue(entering.visible());
        assertEquals(6.0F, entering.rise(), 0.01F);

        RoundEndCard.View holding = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1, 20);
        assertEquals(0.0F, holding.rise(), 0.01F);
        assertTrue(holding.visible());

        int beforeExit = RoundEndCard.ROUND_END_TICKS - RoundEndCard.EXIT_TICKS / 2;
        RoundEndCard.View leaving = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1,
                beforeExit);
        assertTrue(leaving.visible());
        assertTrue(leaving.alpha() < 1.0F, "the exit fades the card out");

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
                "the counter stops at the documented window");
    }
}
