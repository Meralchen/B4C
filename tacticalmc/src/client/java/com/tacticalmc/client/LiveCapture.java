package com.tacticalmc.client;

import com.tacticalmc.client.hud.Cinematics;
import com.tacticalmc.matchmaking.ClientMatchCache;
import com.tacticalmc.matchmaking.ClientMatchmaking;
import com.tacticalmc.network.ClientPacketHandler;
import com.tacticalmc.network.packet.c2s.ReadyC2SPacket;
import com.tacticalmc.network.packet.c2s.SelectLoadoutC2SPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.ui.screen.TacticalLoadoutScreen;
import com.tacticalmc.ui.screen.TacticalLobbyScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.ScreenshotRecorder;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Dev-only capture run for a real match: it queues through the lobby, joins the
 * match the coordinator hands out, picks a class, readies up and then saves the
 * frames the round itself produces (loadout, HUD, killcam, round card, FINAL
 * KILL, winners stage).
 *
 * <p>Enabled with {@code -Dtacticalmc.capture=true -Dtacticalmc.capture.live=true
 * -Dtacticalmc.captureDir=<dir>}. Every packet here is the client's own
 * (queue, loadout, ready); nothing is injected, so a frame can only appear when
 * the server really reached that phase. The lobby and the countdown come from
 * the same real queue.
 */
public final class LiveCapture {
    private static final long WATCHDOG_MILLIS = 25L * 60L * 1000L;

    private static File outDir;
    private static PrintWriter logFile;
    private static int stage;
    private static int stageTicks;
    private static int phaseTicks;
    private static String lastPhase = "";
    private static final Set<String> CAPTURED = new HashSet<>();
    private static boolean resized;
    private static boolean loadoutSent;

    private LiveCapture() {
    }

    static void init() {
        MinecraftClient mc = MinecraftClient.getInstance();
        String dir = System.getProperty("tacticalmc.captureDir", "captures");
        outDir = new File(dir);
        if (!outDir.isAbsolute()) {
            outDir = new File(mc.runDirectory, dir);
        }
        //noinspection ResultOfMethodCallIgnored
        outDir.mkdirs();
        try {
            logFile = new PrintWriter(new FileWriter(new File(outDir, "capture.log"), true), true);
        } catch (IOException e) {
            System.out.println("[CAPTURE] could not open log: " + e);
        }
        log("begin live capture run " + LocalDateTime.now() + " dir=" + outDir.getAbsolutePath());
        Thread watchdog = new Thread(() -> {
            try {
                Thread.sleep(WATCHDOG_MILLIS);
            } catch (InterruptedException ignored) {
                return;
            }
            log("TIMEOUT: live capture did not finish; exiting with code 2");
            Runtime.getRuntime().halt(2);
        }, "tacticalmc-live-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
        ClientTickEvents.END_CLIENT_TICK.register(LiveCapture::tick);
    }

    private static void tick(MinecraftClient mc) {
        stageTicks++;
        if (!resized && stageTicks > 5) {
            mc.getWindow().setWindowedSize(1280, 720);
            if (mc.options.getGuiScale().getValue() != 1) {
                mc.options.getGuiScale().setValue(1);
            }
            resized = true;
        }
        String phase = com.tacticalmc.client.ClientGameState.phase();
        if (!phase.equals(lastPhase)) {
            log("phase " + lastPhase + " -> " + phase);
            lastPhase = phase;
            phaseTicks = 0;
            if ("LOADOUT".equals(phase)) {
                // Every round re-arms the ready flag; send it again each time.
                loadoutSent = false;
            }
        } else {
            phaseTicks++;
        }
        switch (stage) {
            case 0 -> {
                if (mc.getOverlay() == null && stageTicks > 60) {
                    mc.setScreen(new TacticalLobbyScreen(new TitleScreen()));
                    log("lobby opened");
                    stage = 1;
                    stageTicks = 0;
                }
            }
            case 1 -> {
                if (stageTicks == 25) {
                    save(mc, "02b-lobby-live");
                }
                if (stageTicks > 40) {
                    ClientMatchmaking.get().startQueueing(mc.currentScreen, null);
                    log("queueing through the real coordinator");
                    stage = 2;
                    stageTicks = 0;
                }
            }
            case 2 -> {
                ClientMatchCache cache = ClientMatchmaking.get().cache();
                if (cache != null && cache.ticket() != null && stageTicks > 40) {
                    save(mc, "03b-match-found-live");
                    stage = 3;
                    stageTicks = 0;
                }
            }
            case 3 -> {
                if (mc.player != null && mc.world != null && mc.getOverlay() == null) {
                    log("joined real match world; waiting for LOADOUT");
                    stage = 4;
                    stageTicks = 0;
                }
                if (stageTicks > 20 * 120) {
                    log("ERROR: never joined the handed-off match");
                    Runtime.getRuntime().halt(3);
                }
            }
            case 4 -> {
                if ("LOADOUT".equals(phase)) {
                    if (!loadoutSent) {
                        sendLoadout(mc);
                        loadoutSent = true;
                    }
                    if (phaseTicks == 5 && !(mc.currentScreen instanceof TacticalLoadoutScreen)) {
                        mc.setScreen(new TacticalLoadoutScreen());
                    }
                    if (phaseTicks > 60 && !CAPTURED.contains("04b-loadout-live")) {
                        save(mc, "04b-loadout-live");
                        mc.setScreen(null);
                        stage = 5;
                        stageTicks = 0;
                    }
                }
                if (stageTicks > 20 * 60) {
                    log("WARN: no LOADOUT phase, continuing");
                    stage = 5;
                    stageTicks = 0;
                }
            }
            case 5 -> {
                if ("LIVE".equals(phase)) {
                    // Stand in the defenders' spawn until a bot kills us, and
                    // keep putting ourselves back there when the server pulls
                    // the position back. Dying early, with the team still alive,
                    // is what gives the round time to play the killcam.
                    if (phaseTicks > 4 && mc.player.getHealth() > 0.0F) {
                        // Walk toward the defenders in small steps: the server
                        // rejects a jump of ten blocks ("moved too quickly") and
                        // pulls the player back, but accepts a steady walk.
                        double dx = -10.0D - mc.player.getX();
                        double dz = -10.0D - mc.player.getZ();
                        double distance = Math.hypot(dx, dz);
                        if (distance > 1.0D) {
                            double step = Math.min(0.3D, distance);
                            mc.player.setPosition(mc.player.getX() + dx / distance * step,
                                    mc.player.getY(), mc.player.getZ() + dz / distance * step);
                            if (phaseTicks == 15) {
                                log("walking toward the defenders' spawn");
                            }
                        }
                    }
                    if (phaseTicks == 20) {
                        save(mc, "05b-hud-live");
                    }
                    if (phaseTicks > 45) {
                        stage = 6;
                        stageTicks = 0;
                    }
                }
                if (stageTicks > 20 * 240) {
                    log("WARN: no LIVE phase");
                    stage = 6;
                    stageTicks = 0;
                }
            }
            case 6 -> {
                boolean dead = mc.player != null
                        && (mc.player.isDead() || mc.player.getHealth() <= 0.0F);
                if (dead && Cinematics.killcam() == null
                        && !CAPTURED.contains("05c-death-live")) {
                    save(mc, "05c-death-live");
                }
                if (Cinematics.killcam() != null && phaseTicks > 6) {
                    save(mc, "06b-killcam-live");
                    stage = 7;
                    stageTicks = 0;
                }
                if ("ROUND_END".equals(phase)) {
                    log("WARN: round ended without a killcam for us");
                    stage = 7;
                    stageTicks = 0;
                }
            }
            case 7 -> {
                if ("ROUND_END".equals(phase)) {
                    if (phaseTicks == 30) {
                        save(mc, "07b-round-end-live");
                    }
                    if (phaseTicks >= 104) {
                        save(mc, "08b-final-kill-live");
                        stage = 8;
                        stageTicks = 0;
                    }
                }
            }
            case 8 -> {
                if ("CELEBRATION".equals(phase)) {
                    if (phaseTicks == 70) {
                        save(mc, "09b-victory-live");
                    }
                    if (phaseTicks == 150 && !CAPTURED.contains("10-podium-live")) {
                        save(mc, "10-podium-live");
                        log("live capture complete; waiting for the last copy");
                        try {
                            Thread.sleep(3000L);
                        } catch (InterruptedException ignored) {
                            Thread.currentThread().interrupt();
                        }
                        Runtime.getRuntime().halt(0);
                    }
                }
                if (stageTicks > 20 * 400) {
                    log("WARN: no CELEBRATION phase; ending after the round captures");
                    Runtime.getRuntime().halt(0);
                }
            }
            default -> {
            }
        }
    }

    /** Picks the first class and its first kit, then readies up. */
    private static void sendLoadout(MinecraftClient mc) {
        LoadoutOptionsS2CPacket options = com.tacticalmc.client.ClientGameState.loadoutOptions();
        if (options != null) {
            for (LoadoutOptionsS2CPacket.ClassOption option : options.classes()) {
                List<String> primary = option.primaries();
                List<String> secondary = option.secondaries();
                List<String> gadgets = option.gadgets();
                if (primary.isEmpty()) {
                    continue;
                }
                ClientPacketHandler.send(new SelectLoadoutC2SPacket(option.classId(),
                        primary.get(0),
                        secondary.isEmpty() ? "" : secondary.get(0),
                        gadgets.isEmpty() ? "" : gadgets.get(0)));
                log("selected " + option.classId() + " / " + primary.get(0));
                break;
            }
        } else {
            log("WARN: no loadout options yet");
        }
        ClientPacketHandler.send(new ReadyC2SPacket(true));
        log("ready sent from " + (mc.player == null ? "no player" : mc.player.getGameProfile().getName()));
    }

    private static void save(MinecraftClient mc, String name) {
        CAPTURED.add(name);
        int fw = mc.getWindow().getFramebufferWidth();
        int fh = mc.getWindow().getFramebufferHeight();
        String file = name + ".png";
        ScreenshotRecorder.saveScreenshot(mc.runDirectory, file, mc.getFramebuffer(), message -> {
            File src = new File(new File(mc.runDirectory, ScreenshotRecorder.SCREENSHOTS_DIRECTORY), file);
            File dst = new File(outDir, file);
            try {
                java.nio.file.Files.copy(src.toPath(), dst.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                log("frame=" + name + " framebuffer=" + fw + "x" + fh
                        + " phase=" + com.tacticalmc.client.ClientGameState.phase()
                        + " hudTicks=" + com.tacticalmc.client.ClientGameState.hud().roundEndTicks()
                        + " bytes=" + dst.length() + " file=" + dst.getAbsolutePath());
            } catch (Exception e) {
                log("frame=" + name + " COPY_FAILED=" + e);
            }
        });
    }

    private static void log(String line) {
        String msg = "[CAPTURE] " + line;
        System.out.println(msg);
        if (logFile != null) {
            logFile.println(msg);
        }
    }
}
