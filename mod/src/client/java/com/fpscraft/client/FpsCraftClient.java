package com.fpscraft.client;

import com.fpscraft.client.screen.FpsMainMenuScreen;
import com.fpscraft.client.screen.LoadoutScreen;
import com.fpscraft.game.MatchState;
import com.fpscraft.item.GunItem;
import com.fpscraft.net.FpsNet;
import com.fpscraft.net.HudPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;

/** Client entry point: packets, HUD, keybinds and the capture harness. */
public class FpsCraftClient implements ClientModInitializer {
    private static HudRenderer renderer;

    @Override
    public void onInitializeClient() {
        FpsKeys.register();
        renderer = new HudRenderer();
        HudRenderCallback.EVENT.register(renderer);

        ClientPlayNetworking.registerGlobalReceiver(FpsNet.HUD, (client, handler, buf, sender) -> {
            HudPayload payload = HudPayload.read(buf);
            client.execute(() -> ClientGameState.hud = payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(FpsNet.HIT, (client, handler, buf, sender) -> {
            boolean head = buf.readBoolean();
            int ticks = buf.readVarInt();
            client.execute(() -> {
                ClientGameState.hitTicks = ticks;
                ClientGameState.hitHeadshot = head;
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(FpsNet.KILLCAM, (client, handler, buf, sender) -> {
            int id = buf.readVarInt();
            String name = buf.readString(32);
            int ticks = buf.readVarInt();
            client.execute(() -> {
                ClientGameState.killcamEntityId = id;
                ClientGameState.killcamName = name;
                ClientGameState.killcamTicks = ticks;
                ClientGameState.killcamTotal = ticks;
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(FpsNet.NOTIFY, (client, handler, buf, sender) -> {
            String text = buf.readString(128);
            int color = buf.readInt();
            int ticks = buf.readVarInt();
            client.execute(() -> {
                ClientGameState.notifyText = text;
                ClientGameState.notifyColor = color;
                ClientGameState.notifyTicks = ticks;
                ClientGameState.notifyTotal = ticks;
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(FpsNet.DRONE, (client, handler, buf, sender) -> {
            int id = buf.readVarInt();
            int ticks = buf.readVarInt();
            boolean active = buf.readBoolean();
            client.execute(() -> {
                if (active) {
                    ClientGameState.droneEntityId = id;
                    ClientGameState.droneTicks = ticks;
                    ClientGameState.droneTotal = ticks;
                } else {
                    ClientGameState.droneTicks = 0;
                    ClientGameState.droneEntityId = -1;
                }
            });
        });

        GunItem.clientUseHook = ClientEffects::onGunUse;

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ClientGameState.clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientGameState.clear());

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        CaptureHarness.init();
    }

    private void tick(MinecraftClient client) {
        ClientEffects.tick();
        if (!CaptureHarness.captureMode() && client.currentScreen instanceof TitleScreen) {
            client.setScreen(new FpsMainMenuScreen());
        }
        if (client.player == null || client.world == null) return;

        ClientGameState.tabHeld = client.options.playerListKey.isPressed() || ClientGameState.forceScoreboard;

        if (ClientGameState.killcamTicks > 0) {
            ClientGameState.killcamTicks--;
            if (ClientGameState.killcamTicks == 0) {
                client.setCameraEntity(client.player);
            }
        }
        if (ClientGameState.droneTicks > 0) {
            ClientGameState.droneTicks--;
            if (ClientGameState.droneTicks == 0) {
                ClientGameState.droneEntityId = -1;
                if (ClientGameState.killcamTicks <= 0) client.setCameraEntity(client.player);
            }
        }

        if (client.currentScreen instanceof LoadoutScreen) {
            if (ClientGameState.phase() != MatchState.LOADOUT) client.setScreen(null);
        } else if (ClientGameState.phase() == MatchState.LOADOUT && client.currentScreen == null) {
            client.setScreen(new LoadoutScreen());
        }

        while (FpsKeys.reload.wasPressed()) {
            PacketByteBuf buf = new PacketByteBuf(io.netty.buffer.Unpooled.buffer());
            ClientPlayNetworking.send(FpsNet.RELOAD, buf);
        }
        while (FpsKeys.drone.wasPressed()) {
            PacketByteBuf buf = new PacketByteBuf(io.netty.buffer.Unpooled.buffer());
            ClientPlayNetworking.send(FpsNet.DRONE_REQUEST, buf);
        }

        if (client.getNetworkHandler() != null && client.player.age % 20 == 0) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            int ping = entry == null ? 0 : entry.getLatency();
            PacketByteBuf buf = new PacketByteBuf(io.netty.buffer.Unpooled.buffer());
            buf.writeVarInt(ping);
            ClientPlayNetworking.send(FpsNet.PING, buf);
        }
    }
}
