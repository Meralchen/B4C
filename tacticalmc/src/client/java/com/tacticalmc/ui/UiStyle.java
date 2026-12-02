package com.tacticalmc.ui;

import java.util.Locale;

/**
 * The two HUD/menu looks shipped by B4C TaxtixleMC.
 *
 * <p>{@link #VIDEO} is the default: the stripped-down, full-screen tactical
 * presentation from the reference footage (large pixel titles, translucent
 * slabs, heads along the top edge, a centered Tab board and a cinematic forest
 * loading screen). {@link #NATIVE} is the original B4C interface built around
 * the blue-accent panel kit. Both use the same packets and server rules; this
 * only changes how the client draws them.
 */
public enum UiStyle {
    /** The ProfessorBiggy-inspired tactical interface; the default. */
    VIDEO("VIDEO UI", "If Minecraft was an FPS game", "Full-screen tactical menus, HUD and Tab board."),
    /** The original B4C panel interface. */
    NATIVE("NATIVE UI", "Classic B4C", "The original blue-accent panel interface.");

    private final String label;
    private final String tagline;
    private final String description;

    UiStyle(String label, String tagline, String description) {
        this.label = label;
        this.tagline = tagline;
        this.description = description;
    }

    public String label() {
        return this.label;
    }

    public String tagline() {
        return this.tagline;
    }

    public String description() {
        return this.description;
    }

    /** Parses a stored value, falling back to the video UI. */
    public static UiStyle from(String value) {
        if (value == null || value.isBlank()) {
            return VIDEO;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return VIDEO;
        }
    }
}
