package com.fpscraft;

import com.fpscraft.command.FpsCommand;
import com.fpscraft.game.GameManager;
import com.fpscraft.game.GunServer;
import com.fpscraft.item.FpsItems;
import com.fpscraft.item.GunItem;
import com.fpscraft.net.FpsNet;
import com.fpscraft.sound.FpsSounds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entry point: registries, commands, server lifecycle and C2S handlers. */
public class FpsCraft implements ModInitializer {
    public static final String MOD_ID = "fpscraft";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        FpsItems.register();
        FpsSounds.init();
        com.fpscraft.game.CgmCompat.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                FpsCommand.register(dispatcher));

        ServerLifecycleEvents.SERVER_STARTED.register(GameManager::init);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> GameManager.shutdown());
        ServerTickEvents.END_SERVER_TICK.register(GameManager::tickServer);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            GameManager gm = GameManager.get();
            if (gm != null) gm.onJoin(handler.player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            GameManager gm = GameManager.get();
            if (gm != null) gm.onLeave(handler.player);
        });

        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClient) return ActionResult.PASS;
            GameManager gm = GameManager.get();
            if (gm == null || !(player instanceof ServerPlayerEntity sp)) return ActionResult.PASS;
            if (gm.isHostage(entity)) {
                return gm.tryHostageUse(sp) ? ActionResult.SUCCESS : ActionResult.PASS;
            }
            return ActionResult.PASS;
        });

        ServerPlayNetworking.registerGlobalReceiver(FpsNet.RELOAD, (server, player, handler, buf, sender) ->
                server.execute(() -> {
                    ItemStack stack = player.getMainHandStack();
                    if (stack.getItem() instanceof GunItem gun) GunServer.reload(player, gun, stack);
                }));

        ServerPlayNetworking.registerGlobalReceiver(FpsNet.DRONE_REQUEST, (server, player, handler, buf, sender) ->
                server.execute(() -> {
                    GameManager gm = GameManager.get();
                    if (gm != null) gm.deployDrone(player);
                }));

        ServerPlayNetworking.registerGlobalReceiver(FpsNet.CLASS, (server, player, handler, buf, sender) -> {
            String id = buf.readString(32);
            server.execute(() -> {
                GameManager gm = GameManager.get();
                if (gm != null) gm.setLastClass(player, id);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(FpsNet.PING, (server, player, handler, buf, sender) -> {
            int ms = buf.readVarInt();
            server.execute(() -> {
                GameManager gm = GameManager.get();
                if (gm != null) gm.setPing(player, ms);
            });
        });

        LOGGER.info("FPS Craft {} loaded - 6v6 hostage rescue, server-authoritative.", MOD_ID);
    }
}
