package com.tacticalmc.client;

import com.tacticalmc.client.hud.Cinematics;
import com.tacticalmc.matchmaking.ClientMatchCache;
import com.tacticalmc.matchmaking.MatchCountdownScreen;
import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import com.tacticalmc.network.packet.s2c.KillfeedS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutStateS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.PodiumS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.ui.screen.B4cTitleScreen;
import com.tacticalmc.ui.screen.TacticalLoadoutScreen;
import com.tacticalmc.ui.screen.TacticalLobbyScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.util.ScreenshotRecorder;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Dev-only capture harness for the screenshots in {@code docs/screenshots}.
 *
 * <p>Enabled with {@code -Dtacticalmc.capture=true -Dtacticalmc.captureDir=<dir>}.
 * It walks the B4C surfaces in one run and saves each frame at the framebuffer
 * size with the game's own screenshot code. The title and lobby are the plain
 * screens; the in-match frames are drawn by the same client after it joined the
 * local chalet server, with the match packets built in-process (no live round).
 * The property is never set in a normal client.
 */
public final class CaptureHarness {
    private static boolean enabled;
    private static File outDir;
    private static int stage;
    private static int stageTicks;
    private static final Set<String> CAPTURED = new HashSet<>();
    private static PrintWriter logFile;
    private static MatchStateS2CPacket roundEnd;
    private static MatchStateS2CPacket celebration;
    private static ClientMatchCache cache;
    private static boolean resized;

    /** Called once from the client entrypoint. */
    public static void init() {
        enabled = Boolean.getBoolean("tacticalmc.capture");
        if (!enabled) {
            return;
        }
        String dir = System.getProperty("tacticalmc.captureDir", "captures");
        outDir = new File(dir);
        if (!outDir.isAbsolute()) {
            outDir = new File(MinecraftClient.getInstance().runDirectory, dir);
        }
        //noinspection ResultOfMethodCallIgnored
        outDir.mkdirs();
        try {
            logFile = new PrintWriter(new FileWriter(new File(outDir, "capture.log"), true), true);
        } catch (IOException e) {
            System.out.println("[CAPTURE] could not open log: " + e);
        }
        log("begin capture run " + LocalDateTime.now() + " dir=" + outDir.getAbsolutePath());
        Thread watchdog = new Thread(() -> {
            try {
                Thread.sleep(10 * 60 * 1000L);
            } catch (InterruptedException ignored) {
                return;
            }
            log("TIMEOUT: capture did not finish; exiting with code 2");
            Runtime.getRuntime().halt(2);
        }, "tacticalmc-capture-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
        if (Boolean.getBoolean("tacticalmc.capture.live")) {
            LiveCapture.init();
            return;
        }
        ClientTickEvents.END_CLIENT_TICK.register(CaptureHarness::tick);
    }

    private static void tick(MinecraftClient mc) {
        if (!enabled) {
            return;
        }
        stageTicks++;
        if (!resized && stageTicks > 5) {
            int width = Integer.getInteger("tacticalmc.capture.width", 1280);
            int height = Integer.getInteger("tacticalmc.capture.height", 720);
            int scale = Integer.getInteger("tacticalmc.capture.guiScale", 1);
            mc.getWindow().setWindowedSize(width, height);
            if (mc.options.getGuiScale().getValue() != scale) {
                mc.options.getGuiScale().setValue(scale);
            }
            resized = true;
        }
        if (mc.world != null && stageTicks % 20 == 0) {
            mc.world.getLevelProperties().setTimeOfDay(6000L);
        }
        switch (stage) {
            case 0 -> {
                if (mc.getOverlay() == null && stageTicks > 40) {
                    mc.setScreen(new B4cTitleScreen());
                    if (mc.currentScreen instanceof B4cTitleScreen) {
                        next();
                    }
                }
            }
            case 1 -> {
                if (stageTicks > 25) {
                    captureNow(mc, "01-title-screen");
                }
                if (CAPTURED.contains("01-title-screen")) {
                    next();
                }
            }
            case 2 -> {
                mc.setScreen(new TacticalLobbyScreen(new TitleScreen()));
                next();
            }
            case 3 -> {
                if (stageTicks > 25) {
                    captureNow(mc, "02-lobby");
                }
                if (CAPTURED.contains("02-lobby")) {
                    next();
                }
            }
            case 4 -> {
                // The countdown screen reads a real match_found frame; the token
                // is never used because the run leaves before the countdown ends.
                cache = new ClientMatchCache();
                cache.apply("{\"type\":\"match_found\",\"matchId\":\"capture\","
                        + "\"mapId\":\"chalet\",\"host\":\"127.0.0.1\",\"port\":25565,"
                        + "\"token\":\"capture\",\"team\":\"ALPHA\",\"countdown\":10,"
                        + "\"players\":[]}");
                mc.setScreen(new MatchCountdownScreen(cache, new TacticalLobbyScreen(new TitleScreen())));
                next();
            }
            case 5 -> {
                if (stageTicks > 30) {
                    captureNow(mc, "03-match-found");
                }
                if (CAPTURED.contains("03-match-found")) {
                    next();
                }
            }
            case 6 -> {
                mc.setScreen(null);
                String addr = "127.0.0.1:25565";
                log("connecting to " + addr);
                ConnectScreen.connect(new TitleScreen(), mc, ServerAddress.parse(addr),
                        new ServerInfo("B4C", addr, false), false);
                next();
            }
            case 7 -> {
                if (mc.player != null && mc.world != null && mc.getOverlay() == null) {
                    log("joined world " + mc.world.getRegistryKey().getValue() + " as "
                            + mc.player.getGameProfile().getName());
                    // The arena sits at 0/-60/0; stand at its hostage point and
                    // look across it so the HUD has a real scene behind it.
                    mc.player.setPosition(2.0D, -55.0D, 16.0D);
                    mc.player.setYaw(-140.0F);
                    mc.player.setPitch(-12.0F);
                    mc.player.setVelocity(0.0D, 0.0D, 0.0D);
                    mc.world.getLevelProperties().setTimeOfDay(6000L);
                    setLoadoutState(mc);
                    next();
                }
                if (stageTicks > 1200) {
                    log("ERROR: never joined the world");
                    Runtime.getRuntime().halt(3);
                }
            }
            case 8 -> {
                if (mc.getOverlay() == null) {
                    mc.setScreen(new TacticalLoadoutScreen());
                    next();
                }
                if (stageTicks > 600) {
                    log("WARN: loading overlay never cleared");
                    next();
                }
            }
            case 9 -> {
                if (stageTicks > 30) {
                    captureNow(mc, "04-loadout");
                }
                if (CAPTURED.contains("04-loadout")) {
                    next();
                }
            }
            case 10 -> {
                mc.setScreen(null);
                setLiveState(mc);
                next();
            }
            case 11 -> {
                if (stageTicks > 25) {
                    captureNow(mc, "05-hud");
                }
                if (CAPTURED.contains("05-hud")) {
                    next();
                }
            }
            case 12 -> {
                startKillcam(mc);
                next();
            }
            case 13 -> {
                if (stageTicks > 10) {
                    captureNow(mc, "06-killcam");
                }
                if (CAPTURED.contains("06-killcam")) {
                    next();
                }
            }
            case 14 -> {
                setRoundEnd();
                next();
            }
            case 15 -> {
                if (ClientGameState.hud().roundEndTicks() >= 25 && !CAPTURED.contains("07-round-end")) {
                    captureNow(mc, "07-round-end");
                }
                if (CAPTURED.contains("07-round-end") && ClientGameState.hud().roundEndTicks() >= 104
                        && !CAPTURED.contains("08-final-kill")) {
                    captureNow(mc, "08-final-kill");
                }
                if (CAPTURED.contains("08-final-kill")) {
                    next();
                }
                if (stageTicks > 400) {
                    log("WARN: round-end window left early at tick "
                            + ClientGameState.hud().roundEndTicks());
                    next();
                }
            }
            case 16 -> {
                setCelebration(mc);
                next();
            }
            case 17 -> {
                if (stageTicks > 60) {
                    captureNow(mc, "09-victory-stage");
                }
                if (CAPTURED.contains("09-victory-stage")) {
                    next();
                }
            }
            case 18 -> {
                log("done; captured=" + CAPTURED);
                mc.scheduleStop();
                next();
            }
            default -> {
            }
        }
    }

    private static void setLoadoutState(MinecraftClient mc) {
        List<LoadoutOptionsS2CPacket.ClassOption> classes = new ArrayList<>();
        classes.add(new LoadoutOptionsS2CPacket.ClassOption("assault",
                List.of("cgm:rifle", "cgm:shotgun"), List.of("cgm:pistol"),
                List.of("tacticalmc:drone", "tacticalmc:flashbang")));
        classes.add(new LoadoutOptionsS2CPacket.ClassOption("recon",
                List.of("cgm:rifle", "cgm:heavy_rifle"), List.of("cgm:pistol"),
                List.of("tacticalmc:drone")));
        classes.add(new LoadoutOptionsS2CPacket.ClassOption("assassin",
                List.of("cgm:shotgun", "cgm:machine_pistol"), List.of("cgm:pistol"),
                List.of("tacticalmc:flashbang")));
        classes.add(new LoadoutOptionsS2CPacket.ClassOption("sniper",
                List.of("cgm:sniper_rifle"), List.of("cgm:machine_pistol"),
                List.of("tacticalmc:drone")));
        classes.add(new LoadoutOptionsS2CPacket.ClassOption("heavy",
                List.of("cgm:mini_gun", "cgm:heavy_rifle"), List.of("cgm:pistol"),
                List.of("tacticalmc:flashbang")));
        ClientGameState.loadoutOptions(new LoadoutOptionsS2CPacket(classes));
        UUID me = mc.player == null ? UUID.randomUUID() : mc.player.getUuid();
        String name = mc.player == null ? "Player" : mc.player.getGameProfile().getName();
        ClientGameState.loadoutState(new LoadoutStateS2CPacket(true, List.of(
                new LoadoutStateS2CPacket.Entry(me, name, "ALPHA", "assault",
                        "cgm:rifle", "cgm:pistol", "tacticalmc:drone", false))));
        ClientGameState.match(new MatchStateS2CPacket("capture", "LOADOUT", "chalet", "ALPHA",
                2, 1, 1, 180, 6, 6, null, null, null));
    }

    private static void setLiveState(MinecraftClient mc) {
        ClientGameState.match(new MatchStateS2CPacket("capture", "LIVE", "chalet", "ALPHA",
                2, 1, 1, 175, 5, 6, null, null, null));
        UUID me = mc.player == null ? UUID.randomUUID() : mc.player.getUuid();
        List<ScoreboardS2CPacket.Row> rows = new ArrayList<>();
        rows.add(new ScoreboardS2CPacket.Row(me, "Player448", "ALPHA", 3, 1, 0, 900, 21, true, true));
        rows.add(new ScoreboardS2CPacket.Row(UUID.randomUUID(), "Alice", "ALPHA", 2, 2, 1, 700, 34, true, false));
        rows.add(new ScoreboardS2CPacket.Row(UUID.randomUUID(), "Bob", "ALPHA", 1, 3, 0, 450, 45, true, false));
        rows.add(new ScoreboardS2CPacket.Row(UUID.randomUUID(), "CoolMatt22", "ALPHA", 1, 2, 0, 400, 62, true, false));
        rows.add(new ScoreboardS2CPacket.Row(UUID.randomUUID(), "Dave", "ALPHA", 0, 3, 0, 120, 51, false, false));
        rows.add(new ScoreboardS2CPacket.Row(UUID.randomUUID(), "ObamaGaming", "BRAVO", 4, 1, 0, 1100, 28, true, false));
        rows.add(new ScoreboardS2CPacket.Row(UUID.randomUUID(), "Faze_Nutsack", "BRAVO", 3, 2, 0, 950, 33, true, false));
        rows.add(new ScoreboardS2CPacket.Row(UUID.randomUUID(), "QuandaleDingle", "BRAVO", 2, 1, 1, 720, 41, true, false));
        rows.add(new ScoreboardS2CPacket.Row(UUID.randomUUID(), "Meralchen", "BRAVO", 1, 2, 0, 480, 25, true, false));
        rows.add(new ScoreboardS2CPacket.Row(UUID.randomUUID(), "Alpha", "BRAVO", 1, 1, 0, 300, 58, true, false));
        rows.add(new ScoreboardS2CPacket.Row(UUID.randomUUID(), "Bravo", "BRAVO", 0, 2, 0, 140, 66, true, false));
        ClientGameState.scoreboard(new ScoreboardS2CPacket(rows));
        ClientGameState.hud().addKill(new KillfeedS2CPacket("ObamaGaming", "Dave",
                "cgm:rifle", "BRAVO", "ALPHA", true, false, 4), null);
        ClientGameState.hud().addKill(new KillfeedS2CPacket("Player448", "QuandaleDingle",
                "cgm:shotgun", "ALPHA", "BRAVO", false, false, 3), null);
        ClientGameState.hud().addKill(new KillfeedS2CPacket("Alice", "Alpha",
                "cgm:rifle", "ALPHA", "BRAVO", false, false, 2), null);
    }

    private static void startKillcam(MinecraftClient mc) {
        double x = mc.player == null ? 0 : mc.player.getX();
        double y = mc.player == null ? 64 : mc.player.getY();
        double z = mc.player == null ? 0 : mc.player.getZ();
        float yaw = mc.player == null ? 0 : mc.player.getYaw();
        List<KillcamS2CPacket.Frame> frames = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            frames.add(new KillcamS2CPacket.Frame(i, x + i * 0.05, y + 1.62, z + i * 0.02,
                    yaw + i, 4.0F, 20.0F, "cgm:rifle", i % 20 < 10, i % 7 == 0));
        }
        Cinematics.startKillcam(new KillcamS2CPacket("Faze_Nutsack",
                mc.player == null ? "Player448" : mc.player.getGameProfile().getName(),
                "cgm:rifle", 2, frames));
        ClientGameState.match(new MatchStateS2CPacket("capture", "LIVE", "chalet", "ALPHA",
                2, 1, 1, 170, 5, 6, null, null, null));
    }

    private static void setRoundEnd() {
        Cinematics.reset();
        roundEnd = new MatchStateS2CPacket("capture", "ROUND_END", "chalet", "ALPHA",
                2, 1, 1, 0, 0, 3, null, "BRAVO", "TEAM ELIMINATED");
        ClientGameState.match(roundEnd);
    }

    private static void setCelebration(MinecraftClient mc) {
        Cinematics.reset();
        ClientGameState.match(new MatchStateS2CPacket("capture", "MATCH_END", "chalet", "ALPHA",
                3, 2, 1, 0, 0, 0, "ALPHA", null, null));
        double x = mc.player == null ? 0 : mc.player.getX();
        double y = mc.player == null ? 64 : mc.player.getY();
        double z = mc.player == null ? 0 : mc.player.getZ();
        Cinematics.setPodium(new PodiumS2CPacket(x, y, z, 4.0D));
        celebration = new MatchStateS2CPacket("capture", "CELEBRATION", "chalet", "ALPHA",
                3, 2, 1, 0, 0, 0, "ALPHA", null, null);
        ClientGameState.match(celebration);
    }

    private static void next() {
        stage++;
        stageTicks = 0;
    }

    private static void captureNow(MinecraftClient mc, String name) {
        CAPTURED.add(name);
        int fw = mc.getWindow().getFramebufferWidth();
        int fh = mc.getWindow().getFramebufferHeight();
        String file = name + ".png";
        ScreenshotRecorder.saveScreenshot(mc.runDirectory, file, mc.getFramebuffer(), message -> {
            File src = new File(new File(mc.runDirectory, ScreenshotRecorder.SCREENSHOTS_DIRECTORY), file);
            File dst = new File(outDir, file);
            try {
                Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
                log("frame=" + name + " framebuffer=" + fw + "x" + fh
                        + " phase=" + ClientGameState.phase()
                        + " hudTicks=" + ClientGameState.hud().roundEndTicks()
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

    private CaptureHarness() {
    }
}
