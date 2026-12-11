package com.tacticalmc.client;

import com.tacticalmc.network.ClientPacketHandler;
import com.tacticalmc.network.packet.c2s.DroneControlC2SPacket;
import com.tacticalmc.network.packet.c2s.PickupHostageC2SPacket;
import com.tacticalmc.network.packet.c2s.ReadyC2SPacket;
import com.tacticalmc.network.packet.c2s.SpawnReadyC2SPacket;
import com.tacticalmc.network.packet.s2c.CareerS2CPacket;
import com.tacticalmc.network.packet.s2c.CloseLoadoutS2CPacket;
import com.tacticalmc.network.packet.s2c.DroneCameraS2CPacket;
import com.tacticalmc.network.packet.s2c.HitmarkerS2CPacket;
import com.tacticalmc.network.packet.s2c.IntroS2CPacket;
import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import com.tacticalmc.network.packet.s2c.KillfeedS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutStateS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ObjectiveStateS2CPacket;
import com.tacticalmc.network.packet.s2c.PodiumS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.network.packet.s2c.WaypointS2CPacket;
import com.tacticalmc.TacticalMod;
import com.tacticalmc.client.content.MusicController;
import com.tacticalmc.content.MusicSync;
import com.tacticalmc.client.hud.CameraProjection;
import com.tacticalmc.config.ModConfigs;
import com.tacticalmc.content.ContentIndex;
import com.tacticalmc.content.ContentSource;
import com.tacticalmc.content.GitHubContent;
import com.tacticalmc.client.render.TacticalEntityRenderers;
import com.tacticalmc.client.hud.Cinematics;
import com.tacticalmc.client.hud.CinematicOverlay;
import com.tacticalmc.client.hud.HostageOutline;
import com.tacticalmc.client.hud.PodiumPresentation;
import com.tacticalmc.client.hud.VideoTabBoardOverlay;
import com.tacticalmc.client.hud.VideoHud;
import com.tacticalmc.client.hud.WaypointOverlay;
import com.tacticalmc.matchmaking.ClientMatchmaking;
import com.tacticalmc.matchmaking.MatchCountdownScreen;
import com.tacticalmc.ui.screen.B4cTitleScreen;
import com.tacticalmc.ui.screen.TacticalLoadoutScreen;
import com.tacticalmc.ui.screen.TacticalLobbyScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import com.tacticalmc.ui.screen.MatchDeathScreen;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;

/**
 * Client entrypoint: decodes the match packets into {@link ClientGameState} for
 * the screens and HUD to read, and binds {@code G} to the drone, which sends a
 * control packet the server reads as "deploy my drone" when one is ready.
 *
 * <p>It also opens the loadout screen by itself when the match enters
 * {@code LOADOUT} and takes it away once the round goes live; the screens
 * themselves live in {@code com.tacticalmc.ui.screen}.
 */
public final class TacticalClient implements ClientModInitializer {
    private static KeyBinding droneKey;
    private static KeyBinding loadoutKey;
    private static KeyBinding pickupKey;
    /** Round whose loadout screen has already been opened, so ESC is not undone. */
    private static int loadoutRound = -1;
    /** The music sync runs once, on the first tick with a world. */
    private static boolean musicSyncStarted;
    /** The last match phase this client saw, for the end-of-match handoff. */
    private static String lastPhase = "";
    /** True once the podium has played in the current match. */
    private static boolean watchedCelebration;
    /** True while the client camera rides the drone anchor. */
    private static boolean droneCameraActive;
    /** Last round whose respawn packet this client already sent. */
    private static int respawnRound = -1;
    /** Last round this client reported that its player entity exists. */
    private static int spawnReadyRound = -1;

    @Override
    public void onInitializeClient() {
        CaptureHarness.init();
        ClientPacketHandler.registerReceiver(MatchStateS2CPacket.ID, (client, handler, buf, sender) -> {
            MatchStateS2CPacket packet = MatchStateS2CPacket.read(buf);
            client.execute(() -> ClientGameState.match(packet));
        });
        ClientPacketHandler.registerReceiver(ObjectiveStateS2CPacket.ID, (client, handler, buf, sender) -> {
            ObjectiveStateS2CPacket packet = ObjectiveStateS2CPacket.read(buf);
            client.execute(() -> ClientGameState.objective(packet));
        });
        ClientPacketHandler.registerReceiver(ScoreboardS2CPacket.ID, (client, handler, buf, sender) -> {
            ScoreboardS2CPacket packet = ScoreboardS2CPacket.read(buf);
            client.execute(() -> ClientGameState.scoreboard(packet));
        });
        ClientPacketHandler.registerReceiver(LoadoutOptionsS2CPacket.ID, (client, handler, buf, sender) -> {
            LoadoutOptionsS2CPacket packet = LoadoutOptionsS2CPacket.read(buf);
            client.execute(() -> ClientGameState.loadoutOptions(packet));
        });
        ClientPacketHandler.registerReceiver(LoadoutStateS2CPacket.ID, (client, handler, buf, sender) -> {
            LoadoutStateS2CPacket packet = LoadoutStateS2CPacket.read(buf);
            client.execute(() -> ClientGameState.loadoutState(packet));
        });
        ClientPacketHandler.registerReceiver(IntroS2CPacket.ID, (client, handler, buf, sender) -> {
            IntroS2CPacket packet = IntroS2CPacket.read(buf);
            client.execute(() -> Cinematics.startIntro(packet));
        });
        ClientPacketHandler.registerReceiver(PodiumS2CPacket.ID, (client, handler, buf, sender) -> {
            PodiumS2CPacket packet = PodiumS2CPacket.read(buf);
            client.execute(() -> Cinematics.setPodium(packet));
        });
        ClientPacketHandler.registerReceiver(CareerS2CPacket.ID, (client, handler, buf, sender) -> {
            CareerS2CPacket packet = CareerS2CPacket.read(buf);
            client.execute(() -> ClientGameState.career(packet.entries()));
        });
        ClientPacketHandler.registerReceiver(CloseLoadoutS2CPacket.ID, (client, handler, buf, sender) -> client.execute(() -> {
            if (client.currentScreen instanceof TacticalLoadoutScreen) {
                client.setScreen(null);
            }
        }));
        ClientPacketHandler.registerReceiver(KillcamS2CPacket.ID, (client, handler, buf, sender) -> {
            KillcamS2CPacket packet = KillcamS2CPacket.read(buf);
            client.execute(() -> {
                ClientGameState.killcam(packet);
                Cinematics.startKillcam(packet);
            });
        });
        ClientPacketHandler.registerReceiver(WaypointS2CPacket.ID, (client, handler, buf, sender) -> {
            WaypointS2CPacket packet = WaypointS2CPacket.read(buf);
            client.execute(() -> ClientGameState.waypoints(packet));
        });
        ClientPacketHandler.registerReceiver(KillfeedS2CPacket.ID, (client, handler, buf, sender) -> {
            KillfeedS2CPacket packet = KillfeedS2CPacket.read(buf);
            client.execute(() -> ClientGameState.hud().addKill(packet, localName(client)));
        });
        ClientPacketHandler.registerReceiver(HitmarkerS2CPacket.ID, (client, handler, buf, sender) -> {
            HitmarkerS2CPacket packet = HitmarkerS2CPacket.read(buf);
            client.execute(() -> ClientGameState.hud().addHit(packet.headshot(), packet.killed()));
        });
        ClientPacketHandler.registerReceiver(DroneCameraS2CPacket.ID, (client, handler, buf, sender) -> {
            DroneCameraS2CPacket packet = DroneCameraS2CPacket.read(buf);
            client.execute(() -> {
                if (packet.action() == DroneCameraS2CPacket.Action.ENTER
                        && client.world != null) {
                    var anchor = client.world.getEntityById(packet.droneEntityId());
                    if (anchor != null) {
                        client.setCameraEntity(anchor);
                        droneCameraActive = true;
                    }
                } else {
                    droneCameraActive = false;
                    if (client.player != null) {
                        client.setCameraEntity(client.player);
                    }
                }
            });
        });

        droneKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.tacticalmc.drone", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.tacticalmc"));

        loadoutKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.tacticalmc.loadout", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_L,
                "key.categories.tacticalmc"));
        pickupKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.tacticalmc.pickup", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J,
                "key.categories.tacticalmc"));
        ClientTickEvents.END_CLIENT_TICK.register(TacticalClient::tick);

        TacticalEntityRenderers.register();
        CameraProjection.register();
        WaypointOverlay.register();
        HostageOutline.register();
        VideoHud.register();
        VideoTabBoardOverlay.register();
        CinematicOverlay.register();
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                client.execute(() -> resetForConnection(client)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                client.execute(() -> {
                    resetForConnection(client);
                    ClientMatchmaking.get().onGameDisconnected();
                }));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof MultiplayerScreen) {
                Screens.getButtons(screen).add(ButtonWidget.builder(
                                Text.translatable("screen.tacticalmc.lobby"),
                                button -> openLobby(client, screen))
                        .dimensions(width - 112, 6, 104, 20).build());
            }
        });
    }

    /**
     * The multiplayer screen's B4C button opens the lobby in full screen, the
     * way the reference build does; F11 keeps working because this only ever
     * turns full screen on, never off.
     */
    private static void openLobby(MinecraftClient client, Screen parent) {
        Window window = client.getWindow();
        if (window != null && !window.isFullscreen()) {
            window.toggleFullscreen();
        }
        client.setScreen(new TacticalLobbyScreen(parent));
    }

    /**
     * A new connection must not inherit the last server's HUD: the scoreboard,
     * the round banner, the kill feed and an open loadout all belong to the old
     * world. The screen itself is left alone so connecting never closes the
     * terrain or loading screen.
     */
    private static void resetForConnection(MinecraftClient client) {
        ClientGameState.clear();
        Cinematics.reset();
        PodiumPresentation.restore(client);
        droneCameraActive = false;
        if (client.player != null) {
            client.setCameraEntity(client.player);
        }
        loadoutRound = -1;
        spawnReadyRound = -1;
        respawnRound = -1;
        if (client.currentScreen instanceof TacticalLoadoutScreen
                || client.currentScreen instanceof MatchCountdownScreen) {
            client.setScreen(null);
        }
    }

    private static void tick(MinecraftClient client) {
        // A death inside a match belongs to the killcam, not to the vanilla
        // "You Died" modal. The setScreen mixin blocks it; this closes any
        // screen that still slipped through (another mod, a re-open, a load).
        if (client.currentScreen instanceof DeathScreen) {
            if (ClientGameState.inMatchSession()) {
                // Clearing the screen makes the client put the death screen
                // back on the next tick; an empty screen of our own holds the
                // place and lets the killcam draw.
                System.out.println("[B4C] replaced the vanilla death screen inside a match");
                client.setScreen(new MatchDeathScreen());
            } else {
                System.out.println("[B4C] death screen outside a match session");
            }
        } else if (client.currentScreen instanceof MatchDeathScreen
                && (!ClientGameState.inMatchSession()
                || !"LIVE".equals(ClientGameState.phase())
                && !"ROUND_END".equals(ClientGameState.phase()))) {
            client.setScreen(null);
        }
        if (droneKey != null) {
            while (droneKey.wasPressed()) {
                if (client.player == null) {
                    continue;
                }
                ClientPacketHandler.send(new DroneControlC2SPacket(0.0F, 0.0F, 0.0F,
                        client.player.getYaw(), client.player.getPitch(), false, droneCameraActive));
            }
        }
        if (droneCameraActive) {
            var camera = client.getCameraEntity();
            if (camera == null || camera == client.player) {
                droneCameraActive = false;
            } else if (client.player != null) {
                camera.setYaw(client.player.getYaw());
                camera.setPitch(client.player.getPitch());
            }
        }
        if (loadoutKey != null) {
            while (loadoutKey.wasPressed()) {
                changeLoadout(client);
            }
        }
        if (pickupKey != null) {
            while (pickupKey.wasPressed()) {
                ClientPacketHandler.send(new PickupHostageC2SPacket());
            }
        }
        installTitleScreen(client);
        startMusicSyncOnce(client);
        MusicController.tick(client);
        ClientGameState.hud().matchPhase(ClientGameState.phase());
        ClientGameState.hud().advance();
        Cinematics.tick(client);
        PodiumPresentation.tick(client);
        updateWaypoints(client);
        reportSpawnReady(client);
        respawnAtRoundStart(client);
        updateLoadoutScreen(client);
        leaveFinishedMatch(client);
        suppressVanillaToasts(client);
    }

    /**
     * Swaps the vanilla title screen for the B4C one, every time the game would
     * show it. The B4C screen is not a TitleScreen, so this cannot loop; the
     * vanilla screen stays the parent a lobby returns to.
     */
    private static void installTitleScreen(MinecraftClient client) {
        if (client.currentScreen instanceof TitleScreen) {
            client.setScreen(new B4cTitleScreen());
        }
    }

    /**
     * A finished match ends with the server closing the world, which Minecraft
     * reports as "Connection Lost" even though the match ended normally. Once
     * the podium has been seen, the client takes itself back to the lobby the
     * moment the world goes away, and leaves the world first if the QUEUE
     * phase arrives before the server closes it.
     */
    private static void leaveFinishedMatch(MinecraftClient client) {
        String phase = ClientGameState.phase();
        String before = lastPhase;
        lastPhase = phase;
        if ("CELEBRATION".equals(phase) || "MATCH_END".equals(phase)) {
            if (client.world != null) {
                watchedCelebration = true;
            }
        }
        if (watchedCelebration && client.world == null) {
            watchedCelebration = false;
            backToLobby(client);
            return;
        }
        // A match that ends without a celebration (or a client that missed it)
        // leaves the vanilla "Connection Lost" screen up. The match is over, so
        // the lobby is the right place instead of a dead screen.
        if (client.world == null && client.currentScreen instanceof DisconnectedScreen
                && ("CELEBRATION".equals(phase) || "MATCH_END".equals(phase)
                || "QUEUE".equals(phase))) {
            backToLobby(client);
            return;
        }
        if (!"QUEUE".equals(phase) || "QUEUE".equals(before) || client.world == null
                || client.getNetworkHandler() == null) {
            return;
        }
        watchedCelebration = false;
        backToLobby(client);
        client.world.disconnect();
        client.disconnect(new TacticalLobbyScreen(new TitleScreen()));
    }

    /**
     * The finished match's socket is done with: drop it and put the cache back
     * to idle so the lobby opens ready to queue instead of showing a red
     * "disconnected from the matchmaking server" strip.
     */
    private static void backToLobby(MinecraftClient client) {
        System.out.println("[B4C] match over; returning to the lobby");
        ClientMatchmaking matchmaking = ClientMatchmaking.get();
        matchmaking.releaseSocket();
        matchmaking.cache().reset();
        if (client.currentScreen == null || !(client.currentScreen instanceof TacticalLobbyScreen)) {
            client.setScreen(new TacticalLobbyScreen(new TitleScreen()));
        }
    }

    /**
     * The B4C screens replace the game around them; a vanilla tutorial toast
     * ("Find a tree", "Punch it to collect wood") is the wrong game's advice
     * drawn on top of the lobby, so it is dropped while a B4C surface is up.
     */
    private static void suppressVanillaToasts(MinecraftClient client) {
        if (client.currentScreen instanceof TacticalLobbyScreen
                || client.currentScreen instanceof MatchCountdownScreen
                || client.currentScreen instanceof TacticalLoadoutScreen
                || (client.world != null && !"".equals(ClientGameState.phase()))) {
            client.getToastManager().clear();
        }
    }

    /**
     * Downloads the GitHub music once, in the background, on the first tick that
     * has a connection: the client can start without a network and still play.
     */
    private static void startMusicSyncOnce(MinecraftClient client) {
        if (musicSyncStarted || client.player == null || client.getNetworkHandler() == null) {
            return;
        }
        musicSyncStarted = true;
        ModConfigs.Content content = ModConfigs.get().content;
        if (!content.enabled) {
            return;
        }
        ContentSource source = new GitHubContent(content.owner, content.repo, content.ref,
                ContentIndex.AUDIO_EXTENSIONS);
        Path gameDirectory = client.runDirectory.toPath();
        String musicPath = content.musicPath;
        Thread worker = new Thread(() -> {
            MusicSync.Result result = MusicSync.sync(source, gameDirectory, musicPath);
            if (result.clean()) {
                TacticalMod.LOGGER.info("Music: {} track(s) from {}/{}@{}", result.tracks(),
                        content.owner, content.repo, content.ref);
            } else {
                TacticalMod.LOGGER.warn("Music sync: {}", result.error());
            }
            client.execute(() -> MusicController.setTracks(result.tracks()));
        }, "tacticalmc-music-sync");
        worker.setDaemon(true);
        worker.start();
    }

    private static String localName(MinecraftClient client) {
        return client.player == null ? null : client.player.getGameProfile().getName();
    }

    /**
     * Forgets the world markers as soon as the round stops being live, so the
     * last packet's pins cannot outlive ROUND_END. A missing connection or match
     * state clears them too.
     */
    private static void updateWaypoints(MinecraftClient client) {
        if (ClientGameState.waypoints() == null) {
            return;
        }
        MatchStateS2CPacket match = client.player == null || client.getNetworkHandler() == null
                ? null
                : ClientGameState.match();
        if (match == null || !"LIVE".equals(match.phase())) {
            ClientGameState.waypoints(null);
        }
    }

    /**
     * Opens the loadout screen once per round when the server enters LOADOUT, and
     * closes it again when the round goes live. It only takes over an empty
     * screen, so chat or a pause menu is never replaced, and closing it with ESC
     * keeps it closed for that round. A player who is already ready (their class
     * and guns carried over from the previous round) is not interrupted at all.
     */
    private static void updateLoadoutScreen(MinecraftClient client) {
        if (client.player == null || client.getNetworkHandler() == null) {
            loadoutRound = -1;
            return;
        }
        MatchStateS2CPacket match = ClientGameState.match();
        boolean selecting = match != null && "LOADOUT".equals(match.phase());
        if (!selecting) {
            loadoutRound = -1;
            if (client.currentScreen instanceof TacticalLoadoutScreen) {
                client.setScreen(null);
            }
            return;
        }
        if (match.round() == loadoutRound) {
            return;
        }
        if (localReady(client)) {
            // The server will start the round as soon as everyone is ready, so
            // showing the screen here would only flash it for one tick.
            return;
        }
        if (client.currentScreen == null) {
            client.setScreen(new TacticalLoadoutScreen());
            loadoutRound = match.round();
        }
    }

    /**
     * The server cannot see when this client finished loading the world, and a
     * position packet that arrives before the client has a player entity is
     * dropped. So the client says when it is ready, once per round, and the
     * server places it on the team spawn.
     */
    private static void reportSpawnReady(MinecraftClient client) {
        MatchStateS2CPacket match = ClientGameState.match();
        if (client.player == null || match == null || client.getNetworkHandler() == null) {
            spawnReadyRound = -1;
            return;
        }
        boolean setup = "MAP_INTRO".equals(match.phase()) || "LOADOUT".equals(match.phase())
                || "LIVE".equals(match.phase());
        if (!setup || match.round() == spawnReadyRound || client.player.isDead()) {
            return;
        }
        spawnReadyRound = match.round();
        System.out.println(String.format("[SPAWN] client ready round %d phase=%s at %.1f %.1f %.1f",
                match.round(), match.phase(), client.player.getX(), client.player.getY(),
                client.player.getZ()));
        ClientPacketHandler.send(new SpawnReadyC2SPacket());
    }

    /**
     * A player who died last round stays dead on the client until it asks the
     * server for a respawn. The vanilla screen's Respawn button sends that
     * packet; inside a match that screen is replaced, so the client has to send
     * it itself when the next round is assembled. Without this a death in round
     * one left the player a spectator for the rest of the match.
     */
    private static void respawnAtRoundStart(MinecraftClient client) {
        MatchStateS2CPacket match = ClientGameState.match();
        if (client.player == null || match == null || client.getNetworkHandler() == null) {
            respawnRound = -1;
            return;
        }
        boolean assembling = "LOADOUT".equals(match.phase()) || "MAP_INTRO".equals(match.phase())
                || "MATCH_FOUND".equals(match.phase());
        if (!assembling || match.round() == respawnRound) {
            return;
        }
        respawnRound = match.round();
        if (!client.player.isDead()) {
            return;
        }
        System.out.println("[B4C] requesting respawn for round " + match.round());
        client.player.requestRespawn();
        if (client.currentScreen instanceof MatchDeathScreen) {
            client.setScreen(null);
        }
    }

    /**
     * Reopens the loadout during LOADOUT, even for a player who is already
     * ready: the un-ready packet makes the server wait, so a class or gun pick
     * can still be changed after the first round without a forced screen every
     * round. Outside LOADOUT the key does nothing.
     */
    private static void changeLoadout(MinecraftClient client) {
        if (client.player == null || client.getNetworkHandler() == null) {
            return;
        }
        if (client.currentScreen instanceof TacticalLoadoutScreen) {
            return;
        }
        MatchStateS2CPacket match = ClientGameState.match();
        if (match == null || !"LOADOUT".equals(match.phase()) || client.currentScreen != null) {
            return;
        }
        ClientPacketHandler.send(new ReadyC2SPacket(false));
        loadoutRound = match.round();
        client.setScreen(new TacticalLoadoutScreen());
    }

    /** True when the server already has this player ready for the round. */
    private static boolean localReady(MinecraftClient client) {
        if (client.player == null) {
            return false;
        }
        LoadoutStateS2CPacket state = ClientGameState.loadoutState();
        if (state == null) {
            return false;
        }
        for (LoadoutStateS2CPacket.Entry entry : state.entries()) {
            if (client.player.getUuid().equals(entry.playerId())) {
                return entry.ready();
            }
        }
        return false;
    }

    public TacticalClient() {
        // Fabric instantiates this entrypoint reflectively, so the constructor has
        // to be public; a private one crashes the client before the window opens.
    }
}
