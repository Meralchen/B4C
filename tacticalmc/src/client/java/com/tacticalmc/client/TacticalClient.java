package com.tacticalmc.client;

import com.tacticalmc.network.ClientPacketHandler;
import com.tacticalmc.network.packet.c2s.DroneControlC2SPacket;
import com.tacticalmc.network.packet.s2c.HitmarkerS2CPacket;
import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import com.tacticalmc.network.packet.s2c.KillfeedS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutStateS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.network.packet.s2c.WaypointS2CPacket;
import com.tacticalmc.client.hud.CameraProjection;
import com.tacticalmc.client.render.TacticalEntityRenderers;
import com.tacticalmc.client.hud.Cinematics;
import com.tacticalmc.client.hud.CinematicOverlay;
import com.tacticalmc.client.hud.HostageOutline;
import com.tacticalmc.client.hud.TabBoardOverlay;
import com.tacticalmc.client.hud.TacticalHud;
import com.tacticalmc.client.hud.WaypointOverlay;
import com.tacticalmc.ui.screen.TacticalLoadoutScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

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
    /** Round whose loadout screen has already been opened, so ESC is not undone. */
    private static int loadoutRound = -1;

    @Override
    public void onInitializeClient() {
        ClientPacketHandler.registerReceiver(MatchStateS2CPacket.ID, (client, handler, buf, sender) -> {
            MatchStateS2CPacket packet = MatchStateS2CPacket.read(buf);
            client.execute(() -> ClientGameState.match(packet));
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

        droneKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.tacticalmc.drone", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.tacticalmc"));
        ClientTickEvents.END_CLIENT_TICK.register(TacticalClient::tick);

        TacticalEntityRenderers.register();
        CameraProjection.register();
        WaypointOverlay.register();
        HostageOutline.register();
        TacticalHud.register();
        TabBoardOverlay.register();
        CinematicOverlay.register();
    }

    private static void tick(MinecraftClient client) {
        if (droneKey != null) {
            while (droneKey.wasPressed()) {
                if (client.player == null) {
                    continue;
                }
                ClientPacketHandler.send(new DroneControlC2SPacket(0.0F, 0.0F, 0.0F,
                        client.player.getYaw(), client.player.getPitch(), false, false));
            }
        }
        ClientGameState.hud().matchPhase(ClientGameState.phase());
        ClientGameState.hud().advance();
        Cinematics.tick(client);
        updateWaypoints(client);
        updateLoadoutScreen(client);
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
     * keeps it closed for that round.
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
        if (client.currentScreen == null) {
            client.setScreen(new TacticalLoadoutScreen());
            loadoutRound = match.round();
        }
    }

    private TacticalClient() {
    }
}
