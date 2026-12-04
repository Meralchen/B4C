package com.tacticalmc.hud;

import com.tacticalmc.match.MatchPhase;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;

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
    /** How long the banner is on screen: about 1.5 s, as the footage shows. */
    public static final int VISIBLE_TICKS = 30;
    /** Fade in over the first 6 ticks (0.3 s). */
    public static final int ENTRANCE_TICKS = 6;
    /** Fade out over the last 6 ticks of the visible window. */
    public static final int EXIT_TICKS = 6;

    /** Layout measured on the 1920x1080 frame, mapped onto the 1280x720 canvas. */
    public static final float TITLE_Y = 272.0F;
    public static final float REASON_Y = 406.0F;
    public static final float DETAIL_Y = 478.0F;
    public static final float CENTRE_X = 640.0F;

    public static final float TITLE_SCALE = 12.5F;
    public static final float REASON_SCALE = 6.0F;
    public static final float DETAIL_SCALE = 2.6F;

    public static final int TEXT = 0xFFFFFFFF;
    public static final int DETAIL = 0xE6FFFFFF;

    private RoundEndCard() {
    }

    /** Everything the card draws, already resolved for this frame. */
    public record View(boolean visible, String title, String reason, String scoreline,
                       String roundLabel, String detail, float alpha) {
    }

    /** The drawing surface the card needs; the HUD adapter and the test both supply one. */
    public interface Painter {
        void textCentered(String text, float centreX, float y, float scale, int argb);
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
        if (ageTicks < 0) {
            return new View(false, title, line, score, roundLabel, detail, 0.0F);
        }
        if (ageTicks >= VISIBLE_TICKS) {
            return new View(false, title, line, score, roundLabel, detail, 0.0F);
        }
        float entrance = Math.min(1.0F, ageTicks / (float) ENTRANCE_TICKS);
        float exit = Math.min(1.0F, (VISIBLE_TICKS - ageTicks) / (float) EXIT_TICKS);
        float alpha = Math.max(0.0F, Math.min(entrance, exit));
        return new View(alpha > 0.0F, title, line, score, roundLabel, detail, alpha);
    }

    /**
     * The card for a match frame, or {@code null} when the client must draw
     * nothing. This is the one place that decides whether the match state and
     * the HUD's tick count add up to a visible banner; the screen and the tests
     * both call it.
     */
    public static View forFrame(MatchStateS2CPacket match, HudState hud) {
        if (match == null || hud == null || !"ROUND_END".equals(match.phase()) || hud.roundEndTicks() < 0) {
            return null;
        }
        View view = view(match.team(), match.roundWinnerTeam(), match.roundReason(),
                match.attackerScore(), match.defenderScore(), match.round(), hud.roundEndTicks());
        return view.visible() ? view : null;
    }

    /** Draws one frame of the card; a no-op when the view is not visible. */
    public static void render(Painter painter, View view) {
        if (painter == null || view == null || !view.visible()) {
            return;
        }
        float alpha = view.alpha();
        painter.textCentered(view.title(), CENTRE_X, TITLE_Y, TITLE_SCALE, fade(TEXT, alpha));
        painter.textCentered(view.reason(), CENTRE_X, REASON_Y, REASON_SCALE, fade(TEXT, alpha));
        painter.textCentered(view.detail(), CENTRE_X, DETAIL_Y, DETAIL_SCALE, fade(DETAIL, alpha));
    }

    /** {@code HOSTAGE RESCUED} becomes {@code Hostage Rescued}. */
    static String titleCase(String value) {
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return "Round Over";
        }
        StringBuilder out = new StringBuilder(trimmed.length());
        boolean start = true;
        for (char character : trimmed.toCharArray()) {
            if (Character.isWhitespace(character)) {
                out.append(' ');
                start = true;
            } else if (start) {
                out.append(Character.toUpperCase(character));
                start = false;
            } else {
                out.append(Character.toLowerCase(character));
            }
        }
        return out.toString();
    }

    /** Scales a colour's own alpha by {@code alpha}, keeping its RGB. */
    static int fade(int argb, float alpha) {
        int base = (argb >>> 24) & 0xFF;
        int scaled = Math.round(base * Math.max(0.0F, Math.min(1.0F, alpha)));
        return (scaled << 24) | (argb & 0x00FFFFFF);
    }
}
