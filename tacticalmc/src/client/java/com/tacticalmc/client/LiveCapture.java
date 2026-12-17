package com.tacticalmc.client;

import com.tacticalmc.client.hud.Cinematics;
import com.tacticalmc.client.hud.VideoHud;
import com.tacticalmc.matchmaking.ClientMatchCache;
import com.tacticalmc.matchmaking.ClientMatchmaking;
import com.tacticalmc.network.ClientPacketHandler;
import com.tacticalmc.network.packet.c2s.ReadyC2SPacket;
import com.tacticalmc.network.packet.c2s.SelectLoadoutC2SPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.ui.TacticalUiKit;
import com.tacticalmc.ui.screen.B4cTitleScreen;
import com.tacticalmc.ui.screen.LobbyChrome;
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
    /** Last logged player position, so the trace only prints changes. */
    private static String lastPosition = "";
    private static final Set<String> CAPTURED = new HashSet<>();
    private static boolean resized;
    private static boolean loadoutSent;
    /** Rounds spent trying to die early enough for the killcam to play. */
    private static int killcamAttempts;
    /** Closest distance to the hostage this round, to stop on the way, not past it. */
    private static double closestToHostage = Double.MAX_VALUE;
    /** Ticks the current replay has been visible, so the frame is not taken too early. */
    private static int killcamTicks;
    /** Ticks since the CAREER tab was clicked in the lobby, so the panel is drawn. */
    private static int careerTicks;
    /** Wall-clock time of that click: a slow frame can hide four ticks of change. */
    private static long careerClickedAt;
    /** Tick the real title screen of this run was saved, -1 before it. */
    private static int titleSavedAt = -1;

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

    /** Window width for this run, so the same harness can make the 1920 set. */
    private static int frameWidth() {
        return Integer.getInteger("tacticalmc.capture.width", 1280);
    }

    private static int frameHeight() {
        return Integer.getInteger("tacticalmc.capture.height", 720);
    }

    private static int guiScale() {
        return Integer.getInteger("tacticalmc.capture.guiScale", 1);
    }

    private static void tick(MinecraftClient mc) {
        stageTicks++;
        if (!resized && stageTicks > 5) {
            mc.getWindow().setWindowedSize(frameWidth(), frameHeight());
            if (mc.options.getGuiScale().getValue() != guiScale()) {
                mc.options.getGuiScale().setValue(guiScale());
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
        String position = mc.player == null ? "no player"
                : String.format("%.1f %.1f %.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
        if (!position.equals(lastPosition)) {
            log("player at " + position + " phase=" + phase + " t=" + phaseTicks);
            lastPosition = position;
        }
        if (("CELEBRATION".equals(phase) || "MATCH_END".equals(phase)) && stage < 8) {
            // The match is over: no more rounds, so the podium is the only
            // picture left. Waiting for the next LOADOUT here lost it.
            log("match end reached; going to the winners stage");
            mc.options.forwardKey.setPressed(false);
            stage = 8;
            stageTicks = 0;
        }
        switch (stage) {
            case 0 -> {
                // The game's own start screen, captured from this very run before
                // the lobby is opened. TacticalClient swaps the vanilla title
                // screen for the B4C one every tick, so this is the real screen.
                if (mc.getOverlay() == null && stageTicks > 80 && titleSavedAt < 0
                        && mc.currentScreen instanceof B4cTitleScreen) {
                    save(mc, "01-title-screen-live");
                    titleSavedAt = stageTicks;
                    log("saved the real title screen of this run");
                }
                if (mc.getOverlay() == null && titleSavedAt < 0 && stageTicks > 80
                        && stageTicks % 200 == 0) {
                    log("waiting for the B4C title screen; current="
                            + (mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getSimpleName()));
                }
                if (titleSavedAt >= 0 && stageTicks > titleSavedAt + 20) {
                    mc.setScreen(new TacticalLobbyScreen(new TitleScreen()));
                    log("lobby opened");
                    stage = 1;
                    stageTicks = 0;
                } else if (titleSavedAt < 0 && stageTicks > 20 * 120) {
                    log("WARN: the B4C title screen never appeared; opening the lobby without it");
                    mc.setScreen(new TacticalLobbyScreen(new TitleScreen()));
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
                    if (phaseTicks > 8 && !CAPTURED.contains("04b-loadout-live")) {
                        // The server starts the round the moment every seat is
                        // ready, so a real LOADOUT is about three seconds: save
                        // it early, not on a sixty-tick timer.
                        save(mc, "04b-loadout-live");
                        mc.setScreen(null);
                        stage = 5;
                        stageTicks = 0;
                    }
                }
                if ("LIVE".equals(phase)) {
                    log("round went live before the loadout frame; skipping it");
                    stage = 5;
                    stageTicks = 0;
                }
                if (stageTicks > 20 * 60) {
                    log("WARN: no LOADOUT phase, continuing");
                    stage = 5;
                    stageTicks = 0;
                }
            }
            case 5 -> {
                if ("LIVE".equals(phase)) {
                    // Run into the fight with the real movement keys. Moving
                    // the player by setPosition did not survive the server's
                    // movement check: the player stayed on the spawn, the bots
                    // cleared each other, and the round ended in the same tick
                    // as the death, so no replay could play. A held forward key
                    // is plain gameplay and the server accepts it.
                    if (phaseTicks >= 6 && mc.player.getHealth() > 0.0F) {
                        double dx = -6.0D - mc.player.getX();
                        double dz = -6.0D - mc.player.getZ();
                        double distance = Math.hypot(dx, dz);
                        if (phaseTicks == 6) {
                            mc.player.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
                            closestToHostage = distance;
                            log("running to the hostage, then holding position");
                        }
                        // Stop short of the hostage and stop as soon as the run
                        // passes it: at a low frame rate one tick can jump more
                        // than four blocks, and the earlier check never caught
                        // that, so the player ran out of the arena.
                        boolean passed = distance > closestToHostage;
                        closestToHostage = Math.min(closestToHostage, distance);
                        boolean run = distance > 6.0D && !passed && phaseTicks < 60;
                        mc.options.forwardKey.setPressed(run);
                    } else {
                        mc.options.forwardKey.setPressed(false);
                    }
                    // Save the HUD frame once the player has run into the open:
                    // at the spawn tick a squadmate's body or name tag can fill
                    // the view. The window runs to tick 45, with a fallback there
                    // so a crowded round still yields a HUD frame.
                    if (phaseTicks >= 16 && phaseTicks <= 45 && !CAPTURED.contains("05b-hud-live")) {
                        boolean crowded = !mc.world.getOtherEntities(mc.player,
                                mc.player.getBoundingBox().expand(3.5D)).isEmpty();
                        if (!crowded || phaseTicks == 45) {
                            save(mc, "05b-hud-live");
                        }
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
                // The forward key from stage 5 must not stay held: it kept
                // walking the player out of the arena (400 blocks in one run).
                mc.options.forwardKey.setPressed(false);
                boolean dead = mc.player != null
                        && (mc.player.isDead() || mc.player.getHealth() <= 0.0F);
                if (dead && Cinematics.killcam() == null
                        && !CAPTURED.contains("05c-death-live")) {
                    save(mc, "05c-death-live");
                }
                // The client's own replay starts on the death tick, before the
                // round result is drawn. Give it six ticks to show, then save
                // it even when the round already ended.
                if (Cinematics.killcam() != null) {
                    killcamTicks++;
                    if (killcamTicks >= 6 && !CAPTURED.contains("06b-killcam-live")) {
                        save(mc, "06b-killcam-live");
                        stage = 7;
                        stageTicks = 0;
                    }
                } else if ("ROUND_END".equals(phase) && phaseTicks > 10) {
                    // Half a second for the replay to start: Cinematics ticks
                    // after this harness, so the death tick still sees null.
                    // No replay was recorded at all. Play another round instead
                    // of losing the rest of the match; the podium still comes
                    // at the end.
                    mc.options.forwardKey.setPressed(false);
                    killcamTicks = 0;
                    if (killcamAttempts < 2) {
                        killcamAttempts++;
                        log("WARN: round ended without a killcam for us; retry "
                                + killcamAttempts + " after the next LOADOUT");
                        CAPTURED.remove("05c-death-live");
                        stage = 5;
                        stageTicks = 0;
                    } else {
                        log("WARN: still no killcam; continuing to the round card");
                        stage = 7;
                        stageTicks = 0;
                    }
                }
            }
            case 7 -> {
                if ("ROUND_END".equals(phase)) {
                    // The card starts on the first frame without a replay: right
                    // away when the killcam already played in LIVE (a mid-round
                    // death), or after the replay when the death ended the round.
                    // Its own age is the only reliable clock: a fixed ROUND_END
                    // tick missed the card whenever the replay had finished in LIVE.
                    // Save once the 6-tick entrance is over and before the 6-tick
                    // exit at tick 84 of the 90-tick card.
                    int roundEndTicks = com.tacticalmc.client.ClientGameState.hud().roundEndTicks();
                    int cardAge = VideoHud.cardAge(roundEndTicks);
                    if (Cinematics.killcam() == null && cardAge >= 10 && cardAge <= 78
                            && !CAPTURED.contains("07b-round-end-live")) {
                        save(mc, "07b-round-end-live");
                        log("round card age=" + cardAge + " roundEndTicks=" + roundEndTicks);
                    }
                    if (phaseTicks >= 225) {
                        if (!CAPTURED.contains("07b-round-end-live")) {
                            log("WARN: the round card was never on screen long enough to capture");
                        }
                        save(mc, "08b-final-kill-live");
                        stage = 8;
                        stageTicks = 0;
                    }
                }
            }
            case 8 -> {
                if ("CELEBRATION".equals(phase)) {
                    // First usable tick, not a fixed one: the phase is short and
                    // a slow frame can step straight past an == check. The
                    // letterbox band opens over 20 ticks, so the first frame is
                    // taken once the band and the DEFEAT/VICTORY line are full.
                    if (phaseTicks >= 22 && !CAPTURED.contains("09b-victory-live")) {
                        save(mc, "09b-victory-live");
                    }
                    if (phaseTicks >= 40 && !CAPTURED.contains("10-podium-live")) {
                        save(mc, "10-podium-live");
                        stage = 9;
                        stageTicks = 0;
                    }
                } else if (CAPTURED.contains("09b-victory-live")) {
                    // A slow frame or the server's short CELEBRATION ended the
                    // phase before 40 ticks: the lobby still has the career
                    // history, so go on instead of waiting for a phase that is over.
                    if (!CAPTURED.contains("10-podium-live")) {
                        log("WARN: CELEBRATION ended after the first victory frame");
                    }
                    stage = 9;
                    stageTicks = 0;
                }
                if (stageTicks > 20 * 400) {
                    log("WARN: no CELEBRATION phase; ending after the round captures");
                    Runtime.getRuntime().halt(0);
                }
            }
            case 9 -> {
                // Back in the lobby the CAREER panel has the rounds that just
                // finished; that is the only frame that shows real history.
                // The tab is switched with a real click on the tab header, the
                // same handler a player uses, not by drawing the panel directly.
                if (mc.currentScreen instanceof TacticalLobbyScreen lobby
                        && !com.tacticalmc.client.ClientGameState.career().isEmpty()
                        && !CAPTURED.contains("11-career-live")) {
                    if (careerTicks == 0) {
                        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(lobby.width, lobby.height);
                        TacticalUiKit.Rect tab = LobbyChrome.TABS[2];
                        boolean hit = lobby.mouseClicked(canvas.toScreenX(tab.centerX()),
                                canvas.toScreenY(tab.centerY()), 0);
                        careerClickedAt = System.currentTimeMillis();
                        log("clicked the CAREER tab in the lobby hit=" + hit
                                + " size=" + lobby.width + "x" + lobby.height);
                        log("career entries from CareerS2CPacket: "
                                + com.tacticalmc.client.ClientGameState.career());
                    }
                    careerTicks++;
                    // The framebuffer only changes on a rendered frame, and a
                    // slow software frame can swallow four ticks at once (the
                    // 1920 run saved the pre-click PLAY frame that way). Wait
                    // for real frames, not only ticks.
                    if (careerTicks >= 4
                            && System.currentTimeMillis() - careerClickedAt >= 2500L) {
                        save(mc, "11-career-live");
                        log("live capture complete; waiting for the last copy");
                        try {
                            Thread.sleep(3000L);
                        } catch (InterruptedException ignored) {
                            Thread.currentThread().interrupt();
                        }
                        Runtime.getRuntime().halt(0);
                    }
                }
                if (stageTicks > 20 * 90) {
                    log("WARN: no lobby with career history; ending");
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
