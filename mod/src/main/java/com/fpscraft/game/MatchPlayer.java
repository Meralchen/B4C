package com.fpscraft.game;

import com.fpscraft.net.HudPayload;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.UUID;

/** One seat in a match: a real player or a bot. The server owns every field here. */
public class MatchPlayer {
    public final UUID id;
    public final String name;
    public final Team team;
    public final boolean bot;

    public GameClass gameClass = GameClass.ASSAULT;
    public boolean alive = true;
    public int kills;
    public int deaths;
    public int score;
    public int streak;
    public boolean droneReady;
    public boolean droneUsed;
    public int ping;
    public boolean connected = true;

    public ServerPlayerEntity player;
    public ZombieEntity botEntity;

    public MatchPlayer(UUID id, String name, Team team, boolean bot) {
        this.id = id;
        this.name = name;
        this.team = team;
        this.bot = bot;
    }

    public String kda() {
        return kills + "/" + deaths + "/" + Math.max(0, kills - deaths);
    }

    public HudPayload.Row row(boolean isMe) {
        return new HudPayload.Row(name, kda(), score, ping, alive, isMe, bot);
    }

    public double x() {
        if (bot) return botEntity == null ? 0 : botEntity.getX();
        return player == null ? 0 : player.getX();
    }

    public double y() {
        if (bot) return botEntity == null ? 0 : botEntity.getY();
        return player == null ? 0 : player.getY();
    }

    public double z() {
        if (bot) return botEntity == null ? 0 : botEntity.getZ();
        return player == null ? 0 : player.getZ();
    }

    /** The stack this seat is holding, for weapon labels on the feed and HUD. */
    public net.minecraft.item.ItemStack heldStack() {
        if (bot) return net.minecraft.item.ItemStack.EMPTY;
        return player == null ? net.minecraft.item.ItemStack.EMPTY : player.getMainHandStack();
    }

    public int entityId() {
        if (bot) return botEntity == null ? -1 : botEntity.getId();
        return player == null ? -1 : player.getId();
    }
}
