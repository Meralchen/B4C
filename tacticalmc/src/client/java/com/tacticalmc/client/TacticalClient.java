package com.tacticalmc.client;

import com.tacticalmc.network.ClientPacketHandler;
import com.tacticalmc.network.packet.c2s.DroneControlC2SPacket;
import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutStateS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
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
 * <p>Nothing is drawn here; Tasks 17–21 own the screens, HUD and killcam.
 */
public final class TacticalClient implements ClientModInitializer {
    private static KeyBinding droneKey;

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
            client.execute(() -> ClientGameState.killcam(packet));
        });

        droneKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.tacticalmc.drone", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.tacticalmc"));
        ClientTickEvents.END_CLIENT_TICK.register(TacticalClient::tick);
    }

    private static void tick(MinecraftClient client) {
        if (droneKey == null) {
            return;
        }
        while (droneKey.wasPressed()) {
            if (client.player == null) {
                continue;
            }
            ClientPacketHandler.send(new DroneControlC2SPacket(0.0F, 0.0F, 0.0F,
                    client.player.getYaw(), client.player.getPitch(), false, false));
        }
    }

    private TacticalClient() {
    }
}
