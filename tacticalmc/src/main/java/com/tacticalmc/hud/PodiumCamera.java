package com.tacticalmc.hud;

/**
 * The celebration camera: an orbit around the podium the winning side was
 * teleported to, plus the letterbox bands that open and close with the phase.
 *
 * <p>Pure Java, so the orbit and the band heights can be checked on a server.
 * The client passes the server-authored row centre and half-width from
 * {@code PodiumS2CPacket}; a winner is only one seat, so the local player's
 * position is not the row. The camera mixin applies the pose it returns.
 */
public final class PodiumCamera {
    /** The celebration phase's length, from {@code MatchPhase.CELEBRATION}. */
    public static final int CELEBRATION_TICKS = 460;
    /** What the camera looks at, above the podium floor. */
    public static final double LOOK_HEIGHT = 1.2D;
    /**
     * Vertical field of view of the celebration shot. Narrower than gameplay
     * so the camera can stand back far enough for the six winners to read at
     * the same size (f0108), instead of the near player towering over the far.
     */
    public static final double PODIUM_FOV = 40.0D;
    /**
     * Distance from the row centre that gives the reference framing: a
     * 1.8-block winner fills about 45% of the 40-degree frame, head near 30%
     * from the top and feet near 75%, like frame f0108.
     */
    public static final double FRAME_DISTANCE = 5.6D;
    /** Full letterbox band height, as the HUD spec asks. */
    public static final int MAX_BAND = 60;
    /** Ticks the bands take to open or close. */
    public static final int BAND_EASE_TICKS = 20;

    /** A camera pose for one frame of the orbit. */
    public record Orbit(double x, double y, double z, float yaw, float pitch, float progress) {
    }

    /** A chosen framing: base angle, radius and height around the row. */
    public record Pose(double angle, double radius, double height) {
    }

    /** One world sightline test, supplied by the client's raycast. */
    public interface Occlusion {
        boolean clear(double eyeX, double eyeY, double eyeZ,
                      double targetX, double targetY, double targetZ);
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

    /**
     * Chooses a framing whose three sightlines (left edge, centre, right edge of
     * the row) and both ends of the orbit swing are clear. Every candidate is
     * rejected when its own eye point is inside geometry. A high overhead pose
     * is the final fallback; it is outside the world surface and cannot end in a
     * wall or ceiling, even when every orbit candidate is blocked.
     */
    public static Pose choose(double centreX, double centreY, double centreZ,
                              double halfWidth, Occlusion occlusion) {
        double safeHalfWidth = Math.max(1.0D, halfWidth);
        // The first radius is the reference framing; a wider row backs off so
        // the whole line still fits, and the next two keep the same distance
        // stepping back if geometry blocks the front sightlines.
        double frame = Math.max(FRAME_DISTANCE, safeHalfWidth + 0.4D);
        if (occlusion == null) {
            return new Pose(Math.PI / 2.0, frame, 1.4D);
        }
        double[] angles = {Math.PI / 2.0, Math.PI / 4.0, 3.0 * Math.PI / 4.0,
                0.0, Math.PI, -Math.PI / 4.0, 5.0 * Math.PI / 4.0, -Math.PI / 2.0};
        // The reference (f0108) frames the six winners chest-high, head to
        // feet, across the frame: the first candidate stands square in front
        // of the row with the eye at chest height (1.05) so the horizon runs
        // behind the row like in the video.
        double[] radii = {frame, frame + 1.5D, frame + 3.0D};
        double[] heights = {1.05D, 1.4D, 1.9D};
        for (double angle : angles) {
            for (double radius : radii) {
                for (double height : heights) {
                    if (framingClear(centreX, centreY, centreZ, safeHalfWidth,
                            angle, radius, height, occlusion)) {
                        return new Pose(angle, radius, height);
                    }
                }
            }
        }
        // No orbit is clear: look straight down from above the build limit. The
        // overworld is 320 blocks tall, so this eye is outside every possible
        // roof and the pose cannot be a wall or ceiling shot even on the yacht.
        double overhead = 320.0D;
        return new Pose(Math.PI / 2.0, 0.0D, overhead);
    }

    private static boolean framingClear(double centreX, double centreY, double centreZ,
                                        double halfWidth, double angle, double radius,
                                        double height, Occlusion occlusion) {
        double[] swings = {-0.45D, 0.0D, 0.45D};
        for (double swing : swings) {
            double a = angle + swing;
            double eyeX = centreX + Math.cos(a) * radius;
            double eyeY = centreY + height;
            double eyeZ = centreZ + Math.sin(a) * radius;
            for (double offset : new double[]{-halfWidth, 0.0D, halfWidth}) {
                if (!occlusion.clear(eyeX, eyeY, eyeZ, centreX + offset,
                        centreY + LOOK_HEIGHT, centreZ)) {
                    return false;
                }
            }
        }
        return true;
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
