package com.tacticalmc.hud;

/**
 * The celebration camera: an orbit around the podium the winning side was
 * teleported to, plus the letterbox bands that open and close with the phase.
 *
 * <p>Pure Java, so the orbit and the band heights can be checked on a server.
 * The client passes the local player's position as the centre — the round
 * controller has already moved the winners to the podium — and the camera mixin
 * applies the pose it returns.
 */
public final class PodiumCamera {
    /** The celebration phase's length, from {@code MatchPhase.CELEBRATION}. */
    public static final int CELEBRATION_TICKS = 460;
    /** Distance from the podium the camera orbits at. */
    public static final double RADIUS = 8.0D;
    /** Height above the podium. */
    public static final double HEIGHT = 10.0D;
    /** What the camera looks at, above the podium floor. */
    public static final double LOOK_HEIGHT = 1.2D;
    /** Full letterbox band height, as the HUD spec asks. */
    public static final int MAX_BAND = 60;
    /** Ticks the bands take to open or close. */
    public static final int BAND_EASE_TICKS = 20;

    /** A camera pose for one frame of the orbit. */
    public record Orbit(double x, double y, double z, float yaw, float pitch, float progress) {
    }

    /** The orbit at {@code ticks} into a celebration of {@code duration} ticks. */
    public static Orbit orbit(double centerX, double centerY, double centerZ, float ticks, int duration) {
        return orbitAt(centerX, centerY, centerZ, ticks, duration, Math.PI / 2.0, RADIUS, HEIGHT);
    }

    /** An orbit around {@code baseAngle}, swinging a little rather than a full wall-clipping circle. */
    public static Orbit orbitAt(double centerX, double centerY, double centerZ, float ticks, int duration,
                                double baseAngle, double radius, double height) {
        int safeDuration = Math.max(1, duration);
        float progress = Math.max(0.0F, Math.min(1.0F, ticks / safeDuration));
        double angle = baseAngle + Math.sin(progress * Math.PI * 2.0) * 0.55D;
        double x = centerX + Math.cos(angle) * radius;
        double z = centerZ + Math.sin(angle) * radius;
        double y = centerY + height;
        double dx = centerX - x;
        double dz = centerZ - z;
        double dy = (centerY + LOOK_HEIGHT) - y;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return new Orbit(x, y, z, yaw, pitch, progress);
    }

    /** Band height in canvas pixels: opens over 20 ticks, closes over the last 20. */
    public static int bandHeight(float ticks, int duration, int maxBand) {
        int safeDuration = Math.max(1, duration);
        float safeTicks = Math.max(0.0F, Math.min(safeDuration, ticks));
        float opening = Math.min(1.0F, safeTicks / BAND_EASE_TICKS);
        float closing = Math.min(1.0F, (safeDuration - safeTicks) / BAND_EASE_TICKS);
        return Math.round(Math.max(0, maxBand) * Math.min(opening, closing));
    }

    /**
     * {@code VICTORY} for the winning side, {@code DEFEAT} for the other, and
     * blank with no winner or for a pure spectator who has no side to win or
     * lose with.
     */
    public static String resultText(String winnerTeam, String localTeam) {
        if (winnerTeam == null || winnerTeam.isBlank()) {
            return "";
        }
        if (localTeam == null || localTeam.isBlank() || "SPECTATOR".equalsIgnoreCase(localTeam)) {
            return "";
        }
        return winnerTeam.equalsIgnoreCase(localTeam) ? "VICTORY" : "DEFEAT";
    }

    private PodiumCamera() {
    }
}
