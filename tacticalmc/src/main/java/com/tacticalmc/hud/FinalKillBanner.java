package com.tacticalmc.hud;

import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;

import java.util.Locale;

/**
 * The FINAL KILL banner from the reference footage (2:30): one white, all-caps
 * line at the top centre of the frame, no panel and no dim, shown after the
 * round card has cleared and only when the round was decided by elimination.
 *
 * <p>The footage runs the round card first ("Round Lost / Team Eliminated",
 * 2:25) and the banner a moment later over the still-live world. The card
 * therefore owns the first {@link RoundEndCard#VISIBLE_TICKS} ticks of
 * ROUND_END and this banner owns the rest, with a short gap between them.
 *
 * <p>Pure Java: the HUD adapter and the tests both pass a
 * {@link RoundEndCard.Painter}, so the layout is checked without a client.
 */
public final class FinalKillBanner {
    /** First tick of ROUND_END that shows the banner; the card has cleared. */
    public static final int START_TICK = 220;
    /** Ticks the banner is on screen, to the end of the round-end phase. */
    public static final int VISIBLE_TICKS = RoundEndCard.ROUND_END_TICKS - START_TICK;
    /** Fade in and out, 6 ticks each. */
    public static final int FADE_TICKS = 6;

    /** Measured from frame 2:30: top centre, about a third of the frame wide. */
    public static final float CENTRE_X = 640.0F;
    public static final float Y = 96.0F;
    public static final float SCALE = 7.0F;
    public static final int TEXT = 0xFFFFFFFF;
    public static final String LABEL = "FINAL KILL";

    private FinalKillBanner() {
    }

    /** Everything the banner draws for one frame. */
    public record View(boolean visible, String text, float alpha) {
    }

    /**
     * The banner for a round-end frame. It needs an elimination reason: a round
     * that ended on the clock or on the hostage has no final kill to name.
     */
    public static View view(String reason, int ageTicks) {
        boolean elimination = reason != null
                && reason.toUpperCase(Locale.ROOT).contains("ELIMINAT");
        if (!elimination || ageTicks < START_TICK || ageTicks >= RoundEndCard.ROUND_END_TICKS) {
            return new View(false, LABEL, 0.0F);
        }
        float entrance = Math.min(1.0F, (ageTicks - START_TICK) / (float) FADE_TICKS);
        float exit = Math.min(1.0F, (RoundEndCard.ROUND_END_TICKS - ageTicks) / (float) FADE_TICKS);
        float alpha = Math.max(0.0F, Math.min(entrance, exit));
        return new View(alpha > 0.0F, LABEL, alpha);
    }

    /** The banner for a match frame, or {@code null} when nothing may draw. */
    public static View forFrame(MatchStateS2CPacket match, HudState hud) {
        if (match == null || hud == null || !"ROUND_END".equals(match.phase())
                || hud.roundEndTicks() < 0) {
            return null;
        }
        View view = view(match.roundReason(), hud.roundEndTicks());
        return view.visible() ? view : null;
    }

    /** Draws one frame; a no-op when the view is not visible. */
    public static void render(RoundEndCard.Painter painter, View view) {
        if (painter == null || view == null || !view.visible()) {
            return;
        }
        painter.textCentered(view.text(), CENTRE_X, Y, SCALE,
                RoundEndCard.fade(TEXT, view.alpha()));
    }
}
