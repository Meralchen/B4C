package com.tacticalmc.hud;

import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the FINAL KILL banner from frame 2:30: one white line at the top centre,
 * after the round card, only for an elimination, with a short fade.
 */
class FinalKillBannerTest {

    private static final class Recorder implements RoundEndCard.Painter {
        private final List<String> texts = new ArrayList<>();
        private final List<Float> ys = new ArrayList<>();
        private final List<Float> centres = new ArrayList<>();
        private final List<Float> scales = new ArrayList<>();

        @Override
        public int textWidth(String text, float scale) {
            return Math.round(text.length() * 6.0F * scale);
        }

        @Override
        public void textCentered(String text, float centreX, float y, float scale, int argb) {
            this.texts.add(text);
            this.centres.add(centreX);
            this.ys.add(y);
            this.scales.add(scale);
        }
    }

    @Test
    void theBannerWaitsForTheRoundCardAndThenShowsFinalKill() {
        assertFalse(FinalKillBanner.view("TEAM ELIMINATED", 0).visible(),
                "nothing on the first frame");
        assertFalse(FinalKillBanner.view("TEAM ELIMINATED", FinalKillBanner.START_TICK - 1).visible(),
                "the round card still owns the frame");
        assertTrue(FinalKillBanner.view("TEAM ELIMINATED", FinalKillBanner.START_TICK + 10).visible());
        assertEquals("FINAL KILL", FinalKillBanner.view("TEAM ELIMINATED",
                FinalKillBanner.START_TICK + 10).text());
        assertFalse(FinalKillBanner.view("TEAM ELIMINATED", RoundEndCard.ROUND_END_TICKS).visible(),
                "the banner clears with the phase");
        assertTrue(FinalKillBanner.START_TICK >= RoundEndCard.VISIBLE_TICKS,
                "the card has cleared before the banner starts");
    }

    @Test
    void onlyAnEliminationHasAFinalKill() {
        assertFalse(FinalKillBanner.view("TIME EXPIRED", FinalKillBanner.START_TICK + 10).visible());
        assertFalse(FinalKillBanner.view("HOSTAGE RESCUED", FinalKillBanner.START_TICK + 10).visible());
        assertFalse(FinalKillBanner.view(null, FinalKillBanner.START_TICK + 10).visible());
        assertTrue(FinalKillBanner.view("team eliminated", FinalKillBanner.START_TICK + 10).visible(),
                "the reason is matched without case");
    }

    @Test
    void theBannerFadesInAndOut() {
        FinalKillBanner.View entering = FinalKillBanner.view("TEAM ELIMINATED",
                FinalKillBanner.START_TICK + FinalKillBanner.FADE_TICKS / 2);
        assertEquals(0.5F, entering.alpha(), 0.01F);
        FinalKillBanner.View leaving = FinalKillBanner.view("TEAM ELIMINATED",
                RoundEndCard.ROUND_END_TICKS - FinalKillBanner.FADE_TICKS / 2);
        assertEquals(0.5F, leaving.alpha(), 0.01F);
    }

    @Test
    void theMatchFrameDecidesWhenTheBannerIsDrawn() {
        HudState hud = new HudState();
        hud.matchPhase("ROUND_END");
        for (int i = 0; i < FinalKillBanner.START_TICK + 10; i++) {
            hud.advance();
        }
        MatchStateS2CPacket ended = new MatchStateS2CPacket("m", "ROUND_END", "chalet", "ALPHA", 1,
                1, 0, 0, 1, 1, "ALPHA", "ALPHA", "TEAM ELIMINATED");
        assertNotNull(FinalKillBanner.forFrame(ended, hud));

        MatchStateS2CPacket timed = new MatchStateS2CPacket("m", "ROUND_END", "chalet", "ALPHA", 1,
                1, 0, 0, 1, 1, "ALPHA", "ALPHA", "TIME EXPIRED");
        assertNull(FinalKillBanner.forFrame(timed, hud));

        MatchStateS2CPacket live = new MatchStateS2CPacket("m", "LIVE", "chalet", "ALPHA", 1,
                0, 0, 100, 1, 1, null, null, null);
        assertNull(FinalKillBanner.forFrame(live, hud));
    }

    @Test
    void theBannerDrawsOneCentredLineAtTheTop() {
        Recorder recorder = new Recorder();
        FinalKillBanner.render(recorder, FinalKillBanner.view("TEAM ELIMINATED", FinalKillBanner.START_TICK + 10));
        assertEquals(1, recorder.texts.size());
        assertEquals("FINAL KILL", recorder.texts.get(0));
        assertEquals(FinalKillBanner.CENTRE_X, recorder.centres.get(0), 0.01F);
        assertEquals(FinalKillBanner.Y, recorder.ys.get(0), 0.01F);
        assertEquals(FinalKillBanner.SCALE, recorder.scales.get(0), 0.01F);
        assertTrue(FinalKillBanner.Y < RoundEndCard.TITLE_Y, "the banner sits above the card");
    }
}
