package com.tacticalmc.client.content;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.content.MusicPack;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.registry.ModRegistries;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundEvent;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Plays a synced track while the match is in {@code MAP_INTRO} or {@code LOADOUT}
 * and stops it once the round goes live, so gunfire is not fighting a soundtrack.
 *
 * <p>The pack that carries the audio is enabled once, on the first tick after a
 * sync, and enabled by id rather than by position so it survives a re-sync. With
 * no tracks on disk nothing plays and nothing is enabled.
 */
@Environment(EnvType.CLIENT)
public final class MusicController {
    public static final String PACK_ID = "file/" + MusicPack.FILE_NAME;

    private static SoundInstance current;
    private static int tracks;
    private static boolean packAttempted;

    private MusicController() {
    }

    /** Called after a sync; zero means nothing to play. */
    public static void setTracks(int count) {
        tracks = Math.max(0, Math.min(count, ModRegistries.MUSIC.size()));
    }

    public static int tracks() {
        return tracks;
    }

    public static void tick(MinecraftClient client) {
        if (client == null || client.player == null) {
            stop(client);
            return;
        }
        if (!packAttempted) {
            packAttempted = true;
            enablePack(client);
        }
        if (tracks == 0) {
            return;
        }
        MatchStateS2CPacket match = ClientGameState.match();
        String phase = match == null ? null : match.phase();
        boolean wanted = "MAP_INTRO".equals(phase) || "LOADOUT".equals(phase);
        if (!wanted) {
            stop(client);
            return;
        }
        if (current != null && client.getSoundManager().isPlaying(current)) {
            return;
        }
        int slot = Math.floorMod(match.round(), tracks);
        SoundEvent event = ModRegistries.MUSIC.get(slot);
        current = PositionedSoundInstance.master(event, 1.0F);
        client.getSoundManager().play(current);
    }

    private static void stop(MinecraftClient client) {
        if (current == null) {
            return;
        }
        if (client != null) {
            client.getSoundManager().stop(current);
        }
        current = null;
    }

    /**
     * Adds the generated pack to the enabled list and reloads once. A client that
     * has already enabled it, or a machine where the folder is read-only, is left
     * alone: the pack simply stays off and no track plays.
     */
    private static void enablePack(MinecraftClient client) {
        Path pack = client.runDirectory.toPath().resolve("resourcepacks").resolve(MusicPack.FILE_NAME);
        if (!Files.isRegularFile(pack)) {
            return;
        }
        try {
            if (!client.options.resourcePacks.contains(PACK_ID)) {
                client.options.resourcePacks.add(PACK_ID);
                client.options.write();
                client.reloadResources();
            }
        } catch (RuntimeException e) {
            com.tacticalmc.TacticalMod.LOGGER.warn("Could not enable the generated music pack", e);
        }
    }
}
