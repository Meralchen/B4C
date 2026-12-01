package com.tacticalmc.client.hud;

import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.util.Identifier;

import java.util.UUID;

/**
 * Player heads drawn from the skin texture, shared by the HUD strip and the TAB
 * panel. The face is the 8x8 patch at (8,8) of a 64x64 skin; when the client has
 * no list entry (or no skin) the caller draws its own placeholder instead.
 */
@Environment(EnvType.CLIENT)
public final class HudFaces {
    /** Draws the face scaled into {@code size} at the given canvas position. */
    public static boolean drawFace(TacticalUiKit kit, MinecraftClient client, UUID playerId,
                                   float x, float y, float size) {
        if (client == null || client.getNetworkHandler() == null || playerId == null) {
            return false;
        }
        PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(playerId);
        if (entry == null) {
            return false;
        }
        Identifier skin = entry.getSkinTexture();
        if (skin == null) {
            return false;
        }
        kit.context().drawTexture(skin, Math.round(x), Math.round(y), Math.round(size), Math.round(size),
                8.0F, 8.0F, 8, 8, 64, 64);
        return true;
    }

    private HudFaces() {
    }
}
