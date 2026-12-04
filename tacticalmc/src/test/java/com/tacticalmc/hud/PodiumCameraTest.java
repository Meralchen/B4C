package com.tacticalmc.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PodiumCameraTest {
    @Test
    void orbitStaysOnThePodiumRadiusAndLooksAtTheCentre() {
        PodiumCamera.Orbit start = PodiumCamera.orbit(10.0D, 64.0D, 20.0D, 0.0F, 460);
        PodiumCamera.Orbit half = PodiumCamera.orbit(10.0D, 64.0D, 20.0D, 230.0F, 460);
        assertEquals(20.0D + PodiumCamera.RADIUS, start.z(), 0.001D);
        assertEquals(20.0D - PodiumCamera.RADIUS, half.z(), 0.001D);
        assertEquals(64.0D + PodiumCamera.HEIGHT, start.y(), 0.001D);
        assertEquals(0.0F, start.progress(), 0.001F);
        assertEquals(0.5F, half.progress(), 0.001F);
        assertTrue(Math.abs(start.pitch()) > 1.0F, "the orbit tilts toward the podium");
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
