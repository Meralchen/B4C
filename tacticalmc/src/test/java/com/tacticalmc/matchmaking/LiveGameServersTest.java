package com.tacticalmc.matchmaking;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiveGameServersTest {
    private final String previous = System.getProperty(GamePorts.PROPERTY);

    @AfterEach
    void restoreProperty() {
        if (previous == null) {
            System.clearProperty(GamePorts.PROPERTY);
        } else {
            System.setProperty(GamePorts.PROPERTY, previous);
        }
    }

    @Test
    void aDeclaredPortThatAcceptsIsLive() throws IOException {
        try (ServerSocket listener = new ServerSocket(0)) {
            System.setProperty(GamePorts.PROPERTY, "probe-live=" + listener.getLocalPort());
            assertTrue(LiveGameServers.isListening("probe-live"));
        }
    }

    @Test
    void aClosedPortIsNotLive() throws IOException {
        int port;
        try (ServerSocket listener = new ServerSocket(0)) {
            port = listener.getLocalPort();
        }
        System.setProperty(GamePorts.PROPERTY, "probe-dead=" + port);
        assertFalse(LiveGameServers.isListening("probe-dead"));
    }

    @Test
    void anUndeclaredMapIsNotLive() {
        System.setProperty(GamePorts.PROPERTY, "probe-declared=25565");
        assertFalse(LiveGameServers.isListening("probe-undeclared"));
    }

    @Test
    void aSingleMapServerFallsBackToItsOwnPort() throws IOException {
        try (ServerSocket listener = new ServerSocket(0)) {
            assertTrue(LiveGameServers.isListening("solo", Map.of(), listener.getLocalPort()));
        }
        assertFalse(LiveGameServers.isListening("solo", Map.of(), 1));
    }
}
