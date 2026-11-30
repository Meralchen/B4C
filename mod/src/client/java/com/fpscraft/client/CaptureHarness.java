package com.fpscraft.client;

import com.fpscraft.client.screen.FpsMainMenuScreen;
import com.fpscraft.game.MatchState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Dev-only capture harness, enabled with
 * -Dfpscraft.capture=true -Dfpscraft.captureDir=&lt;dir&gt; -Dfpscraft.serverPort=&lt;port&gt;
 *
 * It auto-connects, drives the whole match, saves the exact frames from the spec
 * at the framebuffer size, logs one line per frame and stops the game by itself.
 */
public final class CaptureHarness {
    private static boolean enabled;
    /** When set, do not use /fps endround: let bot combat finish the round. */
    private static boolean naturalRound;
    private static File outDir;
    private static int port;
    private static int captureW = 1280;
    private static int captureH = 720;
    private static int stage;
    private static int stageTicks;
    private static int guardTicks;
    private static boolean sentSolo;
    private static boolean sentEndRound;
    private static int lastForcedRound = -1;
    private static boolean celebrationSeen;
    private static String pendingName;
    private static int pendingMinFrame;
    private static int pendingAge;
    private static final Set<String> CAPTURED = new HashSet<>();
    private static PrintWriter logFile;

    public static boolean captureMode() {
        return enabled;
    }

    /** Screens own the frame in capture mode too; kept for the compare harness. */
    public static boolean suppressHud() {
        return false;
    }

    public static void init() {
        enabled = Boolean.getBoolean("fpscraft.capture");
        if (!enabled) return;
        String dir = System.getProperty("fpscraft.captureDir", "captures");
        outDir = new File(dir);
        if (!outDir.isAbsolute()) outDir = new File(MinecraftClient.getInstance().runDirectory, dir);
        //noinspection ResultOfMethodCallIgnored
        outDir.mkdirs();
        port = Integer.getInteger("fpscraft.serverPort", 25565);
        naturalRound = Boolean.getBoolean("fpscraft.naturalRound");
        captureW = Integer.getInteger("fpscraft.captureW", 1280);
        captureH = Integer.getInteger("fpscraft.captureH", 720);
        try {
            logFile = new PrintWriter(new FileWriter(new File(outDir, "capture.log"), true), true);
        } catch (IOException e) {
            System.out.println("[CAPTURE] could not open log: " + e);
        }
        log("begin capture run " + LocalDateTime.now() + " dir=" + outDir.getAbsolutePath()
                + " port=" + port);
        Thread watchdog = new Thread(() -> {
            try {
                Thread.sleep(6 * 60 * 1000L);
            } catch (InterruptedException ignored) {
            }
            log("TIMEOUT: capture did not finish; exiting with code 2");
            Runtime.getRuntime().halt(2);
        }, "fpscraft-capture-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
        ClientTickEvents.END_CLIENT_TICK.register(CaptureHarness::tick);
    }

    private static void tick(MinecraftClient mc) {
        if (!enabled) return;
        guardTicks++;
        stageTicks++;
        if (guardTicks == 1) {
            log("window framebuffer=" + mc.getWindow().getFramebufferWidth() + "x" + mc.getWindow().getFramebufferHeight()
                    + " scale=" + mc.getWindow().getScaleFactor());
        }
        if (pendingName != null) {
            pendingAge++;
            if (HudRenderer.frames >= pendingMinFrame || pendingAge > 80) {
                String name = pendingName;
                pendingName = null;
                captureNow(mc, name);
            }
        }

        if (mc.getWindow().getFramebufferWidth() != captureW || mc.getWindow().getFramebufferHeight() != captureH) {
            if (guardTicks % 10 == 0) mc.getWindow().setWindowedSize(captureW, captureH);
        }
        if (mc.options.getGuiScale().getValue() != 1 && guardTicks > 5) {
            mc.options.getGuiScale().setValue(1);
        }

        switch (stage) {
            case 0 -> {
                if (guardTicks == 40) {
                    mc.setScreen(new FpsMainMenuScreen());
                }
                if (guardTicks >= 90) {
                    connect(mc);
                    next();
                }
            }
            case 1 -> {
                if (mc.player != null && ClientGameState.hud != null) {
                    log("connected, hud phase=" + ClientGameState.phase() + " fb=" + framebuffer(mc));
                    next();
                }
                if (stageTicks > 400) {
                    log("ERROR: never connected to the server; aborting with code 3");
                    Runtime.getRuntime().halt(3);
                }
            }
            case 2 -> {
                if (ClientGameState.phase() == MatchState.QUEUE && stageTicks > 40 && mc.player != null) {
                    requestCapture("00-queue-real");
                    next();
                }
            }
            case 3 -> {
                if (stageTicks > 30) {
                    mc.world.disconnect();
                    mc.disconnect();
                    mc.setScreen(new FpsMainMenuScreen());
                    next();
                }
            }
            case 4 -> {
                // Leaving a world shows the "Loading terrain" overlay for a while; wait it out,
                // then show and capture the real FPS main menu.
                if (mc.getOverlay() == null) {
                    if (!(mc.currentScreen instanceof FpsMainMenuScreen)) {
                        mc.setScreen(new FpsMainMenuScreen());
                    } else if (!CAPTURED.contains("01-main-menu") && pendingName == null) {
                        requestCapture("01-main-menu");
                    } else if (CAPTURED.contains("01-main-menu") && pendingName == null) {
                        next();
                    }
                }
                if (stageTicks > 400) {
                    next();
                }
            }
            case 5 -> {
                if (stageTicks > 30) {
                    connect(mc);
                    next();
                }
            }
            case 6 -> {
                if (stageTicks == 2 && mc.player != null) {
                    var root = mc.player.networkHandler.getCommandDispatcher().getRoot();
                    log("command tree: fps=" + (root.getChild("fps") != null) + " roots=" + root.getChildren().size());
                }
                if (stageTicks == 40 && mc.player != null && mc.world != null) {
                    log("nearby zombies=" + countSquad(mc));
                }
                if (mc.player != null && ClientGameState.hud != null && stageTicks > 30
                        && stageTicks % 60 == 30 && ClientGameState.phase() == MatchState.QUEUE) {
                    mc.player.networkHandler.sendChatCommand("fps solo");
                    log("sent /fps solo (attempt " + (stageTicks / 60) + ")");
                }
                if (ClientGameState.phase() == MatchState.MATCH_FOUND && mc.getOverlay() == null
                        && mc.currentScreen == null) {
                    requestCapture("03-match-found");
                    next();
                }
                if (stageTicks > 600) {
                    log("ERROR: match never started (phase=" + ClientGameState.phase() + ")");
                    Runtime.getRuntime().halt(4);
                }
            }
            case 7 -> {
                if (ClientGameState.phase() == MatchState.MAP_INTRO) {
                    int t = ClientGameState.hud == null ? 0 : ClientGameState.hud.phaseTicks();
                    if (t >= 30 && !CAPTURED.contains("04-map-intro") && pendingName == null) {
                        requestCapture("04-map-intro");
                    }
                    if (t >= 52 && !CAPTURED.contains("04b-squad-intro") && pendingName == null) {
                        requestCapture("04b-squad-intro");
                    }
                    if (t >= 72 && !CAPTURED.contains("04c-squad-behind") && pendingName == null) {
                        requestCapture("04c-squad-behind");
                        CAPTURED.add("04c-requested");
                    }
                    if (CAPTURED.contains("04c-requested") && pendingName == null) next();
                }
            }
            case 8 -> {
                if (ClientGameState.phase() == MatchState.LOADOUT && stageTicks > 45
                        && !CAPTURED.contains("05-loadout-screen") && pendingName == null) {
                    requestCapture("05-loadout-screen");
                }
                if (CAPTURED.contains("05-loadout-screen") && pendingName == null && stageTicks > 50) {
                    next();
                }
            }
            case 9 -> {
                if (ClientGameState.phase() == MatchState.LIVE && stageTicks > 40 && mc.currentScreen == null
                        && !CAPTURED.contains("02-hud-live") && pendingName == null) {
                    aimAtArena(mc);
                    requestCapture("02-hud-live");
                }
                if (CAPTURED.contains("02-hud-live") && pendingName == null) {
                    next();
                }
            }
            case 10 -> {
                if (stageTicks == 1) {
                    ClientGameState.forceScoreboard = true;
                    ClientGameState.tabHeld = true;
                }
                if (stageTicks > 15 && !CAPTURED.contains("06-scoreboard") && pendingName == null) {
                    requestCapture("06-scoreboard");
                }
                if (CAPTURED.contains("06-scoreboard") && pendingName == null && stageTicks > 20) {
                    next();
                }
            }
            case 11 -> {
                if (stageTicks == 1) {
                    ClientGameState.tabHeld = false;
                    ClientGameState.forceScoreboard = false;
                }
                if (stageTicks == 1 && naturalRound) {
                    log("natural round: no /fps endround, waiting for bot combat");
                }
                if (!naturalRound && ClientGameState.phase() == MatchState.LIVE && !sentEndRound && stageTicks > 200) {
                    if (mc.player != null) {
                        mc.player.networkHandler.sendChatCommand("fps endround alpha");
                        sentEndRound = true;
                        log("sent /fps endround alpha");
                    }
                }
                if (ClientGameState.phase() == MatchState.ROUND_END
                        && ClientGameState.hud != null && ClientGameState.hud.phaseTicks() >= 24
                        && !CAPTURED.contains("07-round-end") && pendingName == null) {
                    requestCapture("07-round-end");
                }
                if (CAPTURED.contains("07-round-end") && pendingName == null) {
                    if (naturalRound && ClientGameState.hud != null) {
                        log("natural round result: " + ClientGameState.hud.subtitle() + " "
                                + ClientGameState.hud.alphaScore() + "-" + ClientGameState.hud.bravoScore()
                                + " at " + stageTicks + " ticks of LIVE");
                    }
                    next();
                }
                if (stageTicks > (naturalRound ? 4200 : 1800)) {
                    log("WARN: no round end within 90 s, capturing whatever is on screen");
                    requestCapture("07-round-end");
                    next();
                }
            }
            case 12 -> {
                // Finish the best-of-three so MATCH_END and CELEBRATION are real states.
                if (stageTicks == 1) {
                    log("forcing the remaining rounds to reach MATCH_END");
                }
                if (ClientGameState.phase() == MatchState.LIVE && ClientGameState.hud != null
                        && ClientGameState.hud.phaseTicks() > 20
                        && lastForcedRound != ClientGameState.hud.round()
                        && ClientGameState.hud.alphaScore() < 2 && ClientGameState.hud.bravoScore() < 2) {
                    if (mc.player != null) {
                        lastForcedRound = ClientGameState.hud.round();
                        mc.player.networkHandler.sendChatCommand("fps endround alpha");
                        log("forced round " + lastForcedRound + " to alpha");
                    }
                }
                if (ClientGameState.phase() == MatchState.MATCH_END && ClientGameState.hud != null
                        && ClientGameState.hud.phaseTicks() >= 15 && !CAPTURED.contains("08-match-end")
                        && pendingName == null) {
                    requestCapture("08-match-end");
                }
                if (CAPTURED.contains("08-match-end") && pendingName == null) {
                    next();
                }
                if (stageTicks > 1800) {
                    log("WARN: never reached MATCH_END, stopping after round end");
                    next();
                }
            }
            case 13 -> {
                if (ClientGameState.phase() == MatchState.CELEBRATION && !celebrationSeen) {
                    celebrationSeen = true;
                    log("CELEBRATION reached after match end");
                }
                if (celebrationSeen && ClientGameState.hud != null
                        && ClientGameState.hud.phaseTicks() > 40) {
                    next();
                }
                if (stageTicks > 1200) {
                    log("WARN: never reached CELEBRATION");
                    next();
                }
            }
            case 14 -> {
                if (stageTicks > 40 && pendingName == null) {
                    log("done; captured=" + CAPTURED);
                    mc.scheduleStop();
                    next();
                }
            }
            default -> {
            }
        }
        if (stage > 14 && guardTicks % 100 == 0) {
            log("exiting");
        }
    }

    private static void next() {
        stage++;
        stageTicks = 0;
    }

    private static void connect(MinecraftClient mc) {
        String addr = "127.0.0.1:" + port;
        log("connecting to " + addr);
        ConnectScreen.connect(mc.currentScreen == null ? new TitleScreen() : mc.currentScreen, mc,
                ServerAddress.parse(addr), new ServerInfo("FPS Craft", addr, false), false);
    }

    private static void requestCapture(String name) {
        pendingName = name;
        pendingMinFrame = HudRenderer.frames + 1;
        pendingAge = 0;
    }

    private static int countSquad(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return -1;
        Vec3d p = mc.player.getPos();
        return mc.world.getEntitiesByClass(ZombieEntity.class,
                new Box(p.x - 24, p.y - 6, p.z - 24, p.x + 24, p.y + 8, p.z + 24), e -> true).size();
    }

    private static void aimAtArena(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        Vec3d eye = mc.player.getPos().add(0, 1.62, 0);
        Vec3d target = null;
        if (ClientGameState.hud != null
                && (ClientGameState.hud.focusX() != 0 || ClientGameState.hud.focusZ() != 0)) {
            target = new Vec3d(ClientGameState.hud.focusX(), ClientGameState.hud.focusY() + 1.0,
                    ClientGameState.hud.focusZ());
        }
        if (target == null) {
            Entity best = null;
            double bestDist = Double.MAX_VALUE;
            for (Entity e : mc.world.getEntitiesByClass(Entity.class, new Box(eye, eye).expand(48), e -> true)) {
                if (e == mc.player || !(e instanceof VillagerEntity)) continue;
                double d = e.squaredDistanceTo(eye);
                if (d < bestDist) {
                    bestDist = d;
                    best = e;
                }
            }
            if (best == null) return;
            target = best.getPos().add(0, 1.1, 0);
        }
        Vec3d t = target;
        double dx = t.x - eye.x;
        double dy = t.y - eye.y;
        double dz = t.z - eye.z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
        mc.player.setYaw(yaw);
        mc.player.setPitch(pitch);
    }

    private static void captureNow(MinecraftClient mc, String name) {
        CAPTURED.add(name);
        int fw = mc.getWindow().getFramebufferWidth();
        int fh = mc.getWindow().getFramebufferHeight();
        String file = name + ".png";
        String hudState = String.valueOf(ClientGameState.phase());
        MatchState phase = ClientGameState.phase();
        int ticks = ClientGameState.hud == null ? 0 : ClientGameState.hud.phaseTicks();
        ScreenshotRecorder.saveScreenshot(mc.runDirectory, file, mc.getFramebuffer(), message -> {
            File src = new File(new File(mc.runDirectory, ScreenshotRecorder.SCREENSHOTS_DIRECTORY), file);
            File dst = new File(outDir, file);
            try {
                Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
                log("frame=" + name + " framebuffer=" + fw + "x" + fh + " hud=" + hudState + " phaseTicks=" + ticks
                        + " bytes=" + dst.length() + " file=" + dst.getAbsolutePath());
            } catch (Exception e) {
                log("frame=" + name + " framebuffer=" + fw + "x" + fh + " hud=" + hudState + " COPY_FAILED=" + e);
            }
        });
    }

    private static String framebuffer(MinecraftClient mc) {
        return mc.getWindow().getFramebufferWidth() + "x" + mc.getWindow().getFramebufferHeight();
    }

    private static void log(String line) {
        String msg = "[CAPTURE] " + line;
        System.out.println(msg);
        if (logFile != null) logFile.println(msg);
    }

    private CaptureHarness() {
    }
}
