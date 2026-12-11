package com.tacticalmc.hud;

import com.tacticalmc.match.MatchPhase;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;

import java.util.Locale;

/**
 * The round-end card, laid out from the reference footage's own frame (2:27.5):
 * two white, mixed-case, centred lines with the vanilla hard shadow, no frame
 * and no dim. The title is half the frame wide, the reason half its size below
 * it; the scoreline and round number the brief asks for sit on a quiet third
 * line. The card fades in for {@link #ENTRANCE_TICKS}, holds, then fades out for
 * {@link #EXIT_TICKS}, matching the footage's roughly 1.5 s banner; the rest of
 * the 140-tick ROUND_END runs with the live HUD alone.
 *
 * <p>Pure Java: the game's HUD adapter passes a {@link Painter}, tests pass a
 * recorder, and the same layout runs in both.
 */
public final class RoundEndCard {
    /** Ticks ROUND_END lasts; the match phase is the only owner of that length. */
    public static final int ROUND_END_TICKS = MatchPhase.ROUND_END.ticks();
    /**
     * The card clears before the phase ends so the FINAL KILL banner (2:30 in
     * the footage) has the top of the frame to itself; the gap between the two
     * is the footage's beat between the result and the last kill.
     */
    public static final int VISIBLE_TICKS = 90;
    /** Fade in over the first 6 ticks (0.3 s). */
    public static final int ENTRANCE_TICKS = 6;
    /** Fade out over the last 6 ticks of the visible window. */
    public static final int EXIT_TICKS = 6;

    /** Layout measured on the 1920x1080 frame, mapped onto the 1280x720 canvas. */
    public static final float TITLE_Y = 300.0F;
    public static final float REASON_Y = 392.0F;
    public static final float DETAIL_Y = 452.0F;
    public static final float CENTRE_X = 640.0F;

    public static final float TITLE_SCALE = 9.0F;
    /** The widest a title may be on the 1280 px card, with a 64 px margin each side. */
    public static final float TITLE_MAX_WIDTH = 1152.0F;
    public static final float REASON_SCALE = 6.0F;
    public static final float DETAIL_SCALE = 2.6F;

    public static final int TEXT = 0xFFFFFFFF;
    public static final int DETAIL = 0xE6FFFFFF;

    private RoundEndCard() {
    }

    /** Everything the card draws, already resolved for this frame. */
    public record View(boolean visible, String title, String reason, String detail, float alpha) {
    }

    /** The drawing surface the card needs; the HUD adapter and the test both supply one. */
    public interface Painter {
        void textCentered(String text, float centreX, float y, float scale, int argb);

        /** Width of {@code text} at {@code scale} in canvas pixels. */
        int textWidth(String text, float scale);
    }

    /**
     * Builds the card for one frame. {@code ageTicks} is the client's own count
     * since ROUND_END began; anything before it (negative) draws nothing.
     */
    public static View view(String localTeam, String roundWinner, String reason,
                            int attackerScore, int defenderScore, int round, int ageTicks) {
        String score = attackerScore + " \u2014 " + defenderScore;
        String roundLabel = "Round " + round;
        boolean decided = roundWinner != null && !roundWinner.isBlank();
        boolean teamKnown = localTeam != null && !localTeam.isBlank() && !"SPECTATOR".equals(localTeam);
        String title;
        if (!teamKnown || !decided) {
            title = "Round Over";
        } else if (roundWinner.equals(localTeam)) {
            title = "Round Won";
        } else {
            title = "Round Lost";
        }
        String line = reason == null || reason.isBlank() ? "Round Over" : titleCase(reason);
        String detail = score + "   //   " + roundLabel;
        if (ageTicks < 0 || ageTicks >= VISIBLE_TICKS) {
            return new View(false, title, line, detail, 0.0F);
        }
        float entrance = Math.min(1.0F, ageTicks / (float) ENTRANCE_TICKS);
        float exit = Math.min(1.0F, (VISIBLE_TICKS - ageTicks) / (float) EXIT_TICKS);
        float alpha = Math.max(0.0F, Math.min(entrance, exit));
        return new View(alpha > 0.0F, title, line, detail, alpha);
    }

    /**
     * The card for a match frame, or {@code null} when the client must draw
     * nothing. This is the one place that decides whether the match state and
     * the HUD's tick count add up to a visible banner; the screen and the tests
     * both call it.
     */
    public static View forFrame(MatchStateS2CPacket match, HudState hud) {
        return forFrame(match, hud, 0);
    }

    /**
     * @param delayTicks ticks of ROUND_END that belong to the killcam; the card
     *                   starts its own clock after them, so the two never share
     *                   the frame
     */
    public static View forFrame(MatchStateS2CPacket match, HudState hud, int delayTicks) {
        if (match == null || hud == null || !"ROUND_END".equals(match.phase()) || hud.roundEndTicks() < 0) {
            return null;
        }
        View view = view(match.team(), match.roundWinnerTeam(), match.roundReason(),
                match.attackerScore(), match.defenderScore(), match.round(),
                hud.roundEndTicks() - Math.max(0, delayTicks));
        return view.visible() ? view : null;
    }

    /** Draws one frame of the card; a no-op when the view is not visible. */
    public static void render(Painter painter, View view) {
        if (painter == null || view == null || !view.visible()) {
            return;
        }
        float alpha = view.alpha();
        float titleScale = TITLE_SCALE;
        int measured = painter.textWidth(view.title(), titleScale);
        if (measured > TITLE_MAX_WIDTH) {
            titleScale *= TITLE_MAX_WIDTH / measured;
        }
        painter.textCentered(view.title(), CENTRE_X, TITLE_Y, titleScale, fade(TEXT, alpha));
        painter.textCentered(view.reason(), CENTRE_X, REASON_Y, REASON_SCALE, fade(TEXT, alpha));
        // The footage (2:25) shows only the title and the reason; the score and
        // the round number stay in the state, not on the card.
    }

    /** {@code HOSTAGE RESCUED} becomes {@code Hostage Rescued}. */
    static String titleCase(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (String word : value.trim().split("\\s+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0)))
                    .append(word.substring(1).toLowerCase(Locale.ROOT));
        }
        return out.isEmpty() ? "Round Over" : out.toString();
    }

    /** Scales a colour's own alpha by {@code alpha}, keeping its RGB. */
    static int fade(int argb, float alpha) {
        int base = (argb >>> 24) & 0xFF;
        int scaled = Math.round(base * Math.max(0.0F, Math.min(1.0F, alpha)));
        return (scaled << 24) | (argb & 0x00FFFFFF);
    }
}
