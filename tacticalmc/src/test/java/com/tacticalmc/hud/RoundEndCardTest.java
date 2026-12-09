package com.tacticalmc.hud;

import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketByteBuf;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the round-end card: the two white lines the reference footage shows, the
 * small scoreline the brief adds, and the fade-only animation. Change a line,
 * the measured layout or the visible window and one of these checks fails; the
 * HUD's use of this class is shown by every committed card frame.
 */
class RoundEndCardTest {

    private static final class Recorder implements RoundEndCard.Painter {
        private final List<String> texts = new ArrayList<>();
        private final List<Float> ys = new ArrayList<>();
        private final List<Float> centres = new ArrayList<>();
        private final List<Float> scales = new ArrayList<>();
        private final List<Integer> colours = new ArrayList<>();

        @Override
        public int textWidth(String text, float scale) {
            // Vanilla's ASCII face is 6 px per glyph at scale 1; this is the
            // conservative metric the shipped title is measured against.
            return Math.round(text.length() * 6.0F * scale);
        }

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
        assertEquals("2 \u2014 0   //   Round 2", view.detail());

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
    void everyShippedTitleFitsTheCardAtTheShippedGuiScale() {
        for (String title : List.of("Round Won", "Round Lost", "Round Over")) {
            int width = Math.round(title.length() * 6.0F * RoundEndCard.TITLE_SCALE);
            assertTrue(width <= RoundEndCard.TITLE_MAX_WIDTH,
                    title + " is " + width + " px, card allows " + RoundEndCard.TITLE_MAX_WIDTH);
        }
        Recorder recorder = new Recorder();
        RoundEndCard.render(recorder, held("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 2));
        float titleScale = recorder.scales.get(recorder.indexOf("Round Won"));
        assertTrue(Math.round("Round Won".length() * 6.0F * titleScale) <= RoundEndCard.TITLE_MAX_WIDTH,
                "the rendered title scale must fit the measured card width");
    }

    @Test
    void theCardFadesInHoldsAndFadesOutInTheFootageWindow() {
        RoundEndCard.View first = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1, 0);
        assertFalse(first.visible(), "nothing on the first frame");

        RoundEndCard.View entering = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1,
                RoundEndCard.ENTRANCE_TICKS / 2);
        assertTrue(entering.visible());
        assertEquals(0.5F, entering.alpha(), 0.01F);

        RoundEndCard.View holding = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1, 15);
        assertEquals(1.0F, holding.alpha(), 0.01F);
        assertTrue(holding.visible());

        int beforeExit = RoundEndCard.VISIBLE_TICKS - RoundEndCard.EXIT_TICKS / 2;
        RoundEndCard.View leaving = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1,
                beforeExit);
        assertTrue(leaving.visible());
        assertEquals(0.5F, leaving.alpha(), 0.01F);

        RoundEndCard.View gone = RoundEndCard.view("ALPHA", "ALPHA", "HOSTAGE RESCUED", 2, 0, 1,
                RoundEndCard.VISIBLE_TICKS);
        assertFalse(gone.visible(), "the banner clears before the next loadout");
        assertEquals(90, RoundEndCard.VISIBLE_TICKS,
                "the card clears before the FINAL KILL banner (frame 2:30)");
        assertTrue(RoundEndCard.VISIBLE_TICKS < RoundEndCard.ROUND_END_TICKS,
                "the phase has room for the final-kill banner");
        Recorder recorder = new Recorder();
        RoundEndCard.render(recorder, gone);
        assertEquals(0, recorder.texts.size(), "an invisible card draws nothing");
    }

    @Test
    void theMatchFrameDecidesWhenTheCardIsDrawn() {
        HudState hud = new HudState();
        hud.matchPhase("ROUND_END");
        hud.advance();
        MatchStateS2CPacket live = new MatchStateS2CPacket("m", "LIVE", "chalet", "ALPHA", 1,
                0, 0, 100, 1, 1, null, null, null);
        assertNull(RoundEndCard.forFrame(live, hud), "no card outside ROUND_END");

        MatchStateS2CPacket ended = new MatchStateS2CPacket("m", "ROUND_END", "chalet", "ALPHA", 1,
                1, 0, 0, 1, 1, "ALPHA", "ALPHA", "HOSTAGE RESCUED");
        RoundEndCard.View view = RoundEndCard.forFrame(ended, hud);
        assertNotNull(view, "a finished round draws the card");
        assertEquals("Round Won", view.title());
        assertEquals("Hostage Rescued", view.reason());
        assertEquals("1 \u2014 0   //   Round 1", view.detail());

        for (int i = 0; i < RoundEndCard.VISIBLE_TICKS; i++) {
            hud.advance();
        }
        assertNull(RoundEndCard.forFrame(ended, hud), "the card is gone after its window");
    }

    @Test
    void theResultFieldsSurviveThePacket() {
        MatchStateS2CPacket packet = new MatchStateS2CPacket("match-1", "ROUND_END", "chalet", "BRAVO", 2,
                1, 2, 0, 0, 1, "BRAVO", "BRAVO", "TIME EXPIRED");
        PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());
        packet.write(buf);
        assertEquals(packet, MatchStateS2CPacket.read(buf));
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
