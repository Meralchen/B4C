package com.tacticalmc.hud;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PodiumCameraTest {
    @Test
    void theChosenFramingStandsInFrontOfTheWholeRow() {
        PodiumCamera.Pose pose = PodiumCamera.choose(10.0D, 64.0D, 20.0D, 2.5D,
                (ex, ey, ez, tx, ty, tz) -> true);
        // The reference (f0108) frames the six winners chest-high: the camera
        // stands square in front of the five-block row at the portrait distance
        // and the narrow podium field of view makes a winner fill about 45% of
        // the frame height, head near the top third and feet near the bottom.
        assertEquals(Math.PI / 2.0, pose.angle(), 0.001D, "square to the front of the row");
        assertEquals(PodiumCamera.FRAME_DISTANCE, pose.radius(), 0.001D,
                "the reference framing distance, clear of the row");
        double angularHeight = Math.toDegrees(2.0D * Math.atan(0.9D / pose.radius()));
        double fill = angularHeight / PodiumCamera.PODIUM_FOV;
        assertTrue(fill >= 0.42D && fill <= 0.50D, "a winner fills about 45% of the frame: " + fill);
        assertTrue(pose.height() >= 0.9D && pose.height() <= 1.5D, "the eye is at chest height");
        PodiumCamera.Orbit start = PodiumCamera.orbitAt(10.0D, 64.0D, 20.0D, 0.0F, 460,
                pose.angle(), pose.radius(), pose.height());
        assertEquals(0.0F, start.progress(), 0.001F);
        assertTrue(Math.abs(start.pitch()) > 1.0F, "the orbit tilts toward the podium");
    }

    @Test
    void theChosenFramingTestsBothRowEdgesAndBothSwingEnds() {
        List<Double> targets = new ArrayList<>();
        PodiumCamera.Pose pose = PodiumCamera.choose(10.0D, 70.0D, -4.0D, 2.5D,
                (ex, ey, ez, tx, ty, tz) -> {
                    targets.add(tx);
                    return true;
                });
        assertNotNull(pose);
        assertTrue(targets.size() >= 9, "three sightlines at three swing positions");
        assertTrue(targets.contains(7.5D), "left edge of the row");
        assertTrue(targets.contains(12.5D), "right edge of the row");
        assertTrue(targets.contains(10.0D), "row centre");
    }

    @Test
    void aFullyBlockedMapFallsBackOutsideGeometryInsteadOfIntoIt() {
        PodiumCamera.Pose pose = PodiumCamera.choose(0.0D, 64.0D, 0.0D, 2.5D,
                (ex, ey, ez, tx, ty, tz) -> false);
        assertEquals(0.0D, pose.radius(), 0.001D, "overhead pose is straight above the row");
        assertTrue(pose.height() >= 320.0D, "fallback stands above the 320-block build limit");
    }

    @Test
    void bandsOpenAndCloseInsideThePhase() {
        assertEquals(0, PodiumCamera.bandHeight(0.0F, 460, 60));
        assertEquals(60, PodiumCamera.bandHeight(20.0F, 460, 60));
        assertEquals(60, PodiumCamera.bandHeight(440.0F, 460, 60));
        assertEquals(0, PodiumCamera.bandHeight(460.0F, 460, 60));
    }

    @Test
    void resultTextBelongsToTheLocalWinners() {
        assertEquals("VICTORY", PodiumCamera.resultText("ALPHA", "ALPHA"));
        assertEquals("DEFEAT", PodiumCamera.resultText("BRAVO", "ALPHA"));
        assertEquals("", PodiumCamera.resultText("", "ALPHA"));
        assertEquals("", PodiumCamera.resultText("ALPHA", "SPECTATOR"));
    }
}
