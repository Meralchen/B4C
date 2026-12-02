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
 * no list entry (or no skin) a block-built head in that player's own colours is
 * drawn instead, so a row never falls back to a bare letter.
 */
@Environment(EnvType.CLIENT)
public final class HudFaces {
    /** A Minecraft head at 1/8 of the face size: hair, skin, eyes and mouth. */
    private static final int[] SKIN_TONES = {
            0xFFE7BB92, 0xFFC8935F, 0xFF9A6A45, 0xFF6E452C, 0xFFF2CFA6, 0xFFB47C52,
    };
    private static final int[] HAIR_TONES = {
            0xFF2A201B, 0xFF141312, 0xFF5C3B22, 0xFF8F6A33, 0xFF2B3946, 0xFF6E2B25,
    };

    /**
     * Draws the face, falling back to a built head. Used by the Video HUD, which
     * wants a head in every slot.
     */
    public static void drawFace(TacticalUiKit kit, MinecraftClient client, UUID playerId,
                               float x, float y, float size) {
        if (drawSkin(kit, client, playerId, x, y, size)) {
            return;
        }
        drawBuiltHead(kit, playerId, x, y, size);
    }

    /**
     * Draws the real skin only, returning false when the client has none. The
     * Native HUD keeps its original letter placeholder.
     */
    public static boolean drawSkin(TacticalUiKit kit, MinecraftClient client, UUID playerId,
                                   float x, float y, float size) {
        if (client == null || client.getNetworkHandler() == null || playerId == null) {
            return false;
        }
        PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(playerId);
        Identifier skin = entry == null ? null : entry.getSkinTexture();
        if (skin == null) {
            return false;
        }
        kit.context().drawTexture(skin, Math.round(x), Math.round(y),
                Math.round(size), Math.round(size), 8.0F, 8.0F, 8, 8, 64, 64);
        return true;
    }

    /**
     * The offline placeholder: an 8x8 head whose skin and hair colours come from
     * the player id, so each row keeps its own face across frames and sessions.
     */
    private static void drawBuiltHead(TacticalUiKit kit, UUID playerId, float x, float y, float size) {
        int hash = playerId == null ? 0 : playerId.hashCode();
        int skin = SKIN_TONES[Math.floorMod(hash, SKIN_TONES.length)];
        int hair = HAIR_TONES[Math.floorMod(hash / 7, HAIR_TONES.length)];
        float u = size / 8.0F;
        kit.rule(x, y, u * 8, u * 8, hair);
        kit.rule(x + u, y + u * 2, u * 6, u * 6, skin);
        kit.rule(x + u * 2, y + u * 4, u, u, 0xFF23282B);
        kit.rule(x + u * 5, y + u * 4, u, u, 0xFF23282B);
        kit.rule(x + u * 3, y + u * 6, u * 2, u, 0xFF8C5848);
    }

    private HudFaces() {
    }
}
