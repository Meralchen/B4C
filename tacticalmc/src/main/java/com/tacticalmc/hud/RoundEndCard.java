package com.tacticalmc.hud;

import java.util.Locale;

/**
 * The round-won card the reference footage shows between rounds: a full-frame
 * dim, a rule and the round's title, reason, scoreline and number, laid out at
 * the points {@code docs/04-HUD-AND-UI-SPEC.md} records.
 *
 * <p>Pure Java: the game's HUD adapter passes a {@link Painter}, tests pass a
 * recorder, and the same layout runs in both. The card fades and rises in for
 * {@link #ENTRANCE_TICKS}, holds, then fades out for {@link #EXIT_TICKS} inside
 * the 140-tick ROUND_END the match state allows.
 */
public final class RoundEndCard {
    /** Ticks ROUND_END lasts, from {@code MatchPhase.ROUND_END}. */
    public static final int ROUND_END_TICKS = 140;
    /** Entrance: 0.5 s of fade and a 12 px rise. */
    public static final int ENTRANCE_TICKS = 10;
    /** Exit: 0.5 s fade before the next loadout opens. */
    public static final int EXIT_TICKS = 10;

    /** Layout taken from the HUD spec's round-end section. */
    public static final float RULE_X = 240.0F;
    public static final float RULE_Y = 286.0F;
    public static final float RULE_WIDTH = 800.0F;
    public static final float RULE_HEIGHT = 2.0F;
    public static final float TITLE_Y = 288.0F;
    public static final float REASON_Y = 396.0F;
    public static final float SCORE_Y = 430.0F;
    public static final float ROUND_Y = 470.0F;
    public static final float CENTRE_X = 640.0F;

    public static final float TITLE_SCALE = 3.2F;
    public static final float REASON_SCALE = 1.6F;
    public static final float SCORE_SCALE = 2.4F;
    public static final float ROUND_SCALE = 1.35F;

    public static final int DIM = 0x66000000;
    public static final int RULE = 0xCCBDEBDF;
    public static final int TITLE_WON = 0xFF8FE3A0;
    public static final int TITLE_LOST = 0xFFE39A9A;
    public static final int TITLE_NEUTRAL = 0xFFE6EDEA;
    public static final int TEXT = 0xFFF2F5F4;

    private RoundEndCard() {
    }

    /** Everything the card draws, already resolved for this frame. */
    public record View(boolean visible, boolean won, String title, int titleColor,
                       String reason, String scoreline, String roundLabel,
                       float alpha, float rise) {
    }

    /** The drawing surface the card needs; the HUD adapter and the test both supply one. */
    public interface Painter {
        void dim(int argb);

        void rule(float x, float y, float width, float height, int argb);

        void textCentered(String text, float centreX, float y, float scale, int argb);
    }

    /**
     * Builds the card for one frame. {@code ageTicks} is the client's own count
     * since ROUND_END began; anything before it (negative) draws nothing.
     */
    public static View view(String localTeam, String roundWinner, String reason,
                            int attackerScore, int defenderScore, int round, int ageTicks) {
        String score = attackerScore + " \u2014 " + defenderScore;
        String roundLabel = "ROUND " + round;
        String line = reason == null || reason.isBlank()
                ? "ROUND OVER"
                : reason.trim().toUpperCase(Locale.ROOT);
        String title;
        int titleColor;
        boolean teamKnown = localTeam != null && !localTeam.isBlank() && !"SPECTATOR".equals(localTeam);
        boolean decided = roundWinner != null && !roundWinner.isBlank();
        if (!teamKnown || !decided) {
            title = "ROUND OVER";
            titleColor = TITLE_NEUTRAL;
        } else if (roundWinner.equals(localTeam)) {
            title = "ROUND WON";
            titleColor = TITLE_WON;
        } else {
            title = "ROUND LOST";
            titleColor = TITLE_LOST;
        }
        if (ageTicks < 0) {
            return new View(false, false, title, titleColor, line, score, roundLabel, 0.0F, 12.0F);
        }
        int age = Math.min(ROUND_END_TICKS, ageTicks);
        float entrance = Math.min(1.0F, age / (float) ENTRANCE_TICKS);
        float exit = Math.min(1.0F, (ROUND_END_TICKS - age) / (float) EXIT_TICKS);
        float alpha = Math.max(0.0F, Math.min(entrance, exit));
        float rise = (1.0F - entrance) * 12.0F;
        return new View(alpha > 0.0F, title.endsWith("WON"), title, titleColor, line, score,
                roundLabel, alpha, rise);
    }

    /** Draws one frame of the card; a no-op when the view is not visible. */
    public static void render(Painter painter, View view) {
        if (painter == null || view == null || !view.visible()) {
            return;
        }
        float alpha = view.alpha();
        float y = view.rise();
        painter.dim(fade(DIM, alpha));
        painter.rule(RULE_X, RULE_Y + y, RULE_WIDTH, RULE_HEIGHT, fade(RULE, alpha));
        painter.textCentered(view.title(), CENTRE_X, TITLE_Y + y, TITLE_SCALE,
                fade(view.titleColor(), alpha));
        painter.textCentered(view.reason(), CENTRE_X, REASON_Y + y, REASON_SCALE,
                fade(TEXT, alpha));
        painter.textCentered(view.scoreline(), CENTRE_X, SCORE_Y + y, SCORE_SCALE,
                fade(TEXT, alpha));
        painter.textCentered(view.roundLabel(), CENTRE_X, ROUND_Y + y, ROUND_SCALE,
                fade(TEXT, alpha));
    }

    /** Scales a colour's own alpha by {@code alpha}, keeping its RGB. */
    public static int fade(int argb, float alpha) {
        int base = (argb >>> 24) & 0xFF;
        int scaled = Math.round(base * Math.max(0.0F, Math.min(1.0F, alpha)));
        return (scaled << 24) | (argb & 0x00FFFFFF);
    }
}
