package com.tacticalmc.hud;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PodiumCameraTest {
    @Test
    void orbitStaysOnThePodiumRadiusAndLooksAtTheCentre() {
        PodiumCamera.Orbit start = PodiumCamera.orbit(10.0D, 64.0D, 20.0D, 0.0F, 460);
        PodiumCamera.Orbit quarter = PodiumCamera.orbit(10.0D, 64.0D, 20.0D, 115.0F, 460);
        assertEquals(20.0D + PodiumCamera.RADIUS, start.z(), 0.001D);
        assertEquals(20.0D + PodiumCamera.RADIUS, quarter.z(), 2.0D);
        assertTrue(quarter.x() < 10.0D, "the safe orbit swings off the square-on start");
        assertEquals(64.0D + PodiumCamera.HEIGHT, start.y(), 0.001D);
        assertEquals(0.0F, start.progress(), 0.001F);
        assertEquals(0.25F, quarter.progress(), 0.001F);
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
