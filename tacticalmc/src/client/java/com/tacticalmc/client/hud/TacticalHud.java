package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.client.ClientUiSettings;
import com.tacticalmc.hud.HudState;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The live tactical HUD, drawn entirely with {@link TacticalUiKit} on the
 * 1280x720 canvas: the score strip with both sides' faces, score tiles and the
 * round clock, the alive counters, the objective chip, the opening
 * {@code TIME: 3:00} banner, hearts and the armour row, the weapon and ammo
 * cluster, the crosshair and hit marker, the kill feed, the streak banner and
 * the local streak count.
 *
 * <p>Everything comes from packets or the client's own player: scores, teams and
 * the clock from {@code MatchStateS2CPacket} and {@code ScoreboardS2CPacket};
 * the feed, banners and hit marker from {@code KillfeedS2CPacket} and
 * {@code HitmarkerS2CPacket} through {@link HudState}; the magazine from the
 * gun stack's {@code AmmoCount} NBT, which the CGM fork writes, with the reserve
 * shown only when the stack carries one. Vanilla's crosshair and hearts are
 * cancelled by {@code InGameHudMixin} because this draws its own.
 */
@Environment(EnvType.CLIENT)
public final class TacticalHud {
    private static final float CLOCK_SCALE = 2.2F;
    private static final int FEED_RIGHT = 1256;
    private static final int FEED_TOP = 26;
    private static final int FEED_STEP = 14;

    private static final int FACE_SIZE = 22;
    private static final int FACE_PAD = 3;
    private static final int ALPHA_FACE_RIGHT = 556;
    private static final int BRAVO_FACE_LEFT = 724;
    private static final int ALPHA_TILE_X = 568;
    private static final int BRAVO_TILE_X = 672;
    private static final int TILE_Y = 4;
    private static final int TILE_WIDTH = 40;
    private static final int TILE_HEIGHT = 44;

    private static final int HEART_X = 549;
    private static final int HEART_Y = 681;
    private static final int HEART_STEP = 8;
    private static final int ARMOUR_X = 633;

    public static void register() {
        HudRenderCallback.EVENT.register(TacticalHud::render);
    }

    private static void render(DrawContext context, float tickDelta) {
        if (ClientUiSettings.video()) {
            VideoHud.render(context, tickDelta);
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) {
            return;
        }
        if (client.options.hudHidden || client.currentScreen != null) {
            return;
        }
        HudState hud = ClientGameState.hud();
        MatchStateS2CPacket match = ClientGameState.match();
        if (match == null || CinematicOverlay.ownsScreen(match.phase())) {
            // Between matches and over the result screen there is nothing to
            // show; keeping the last snapshot on screen is how a finished match
            // used to leave a ghost HUD with its last second frozen on the clock.
            return;
        }
        try (TacticalUiKit kit = TacticalUiKit.begin(context, context.getScaledWindowWidth(),
                context.getScaledWindowHeight())) {
            drawScoreStrip(kit, client, match);
            drawObjective(kit, match);
            if (hud.roundBannerVisible()) {
                drawRoundBanner(kit, match);
            }
            drawStreak(kit, hud);
            drawFeed(kit, hud);
            drawHealth(kit, client.player);
            drawAmmo(kit, client.player);
            drawCrosshair(kit, hud);
        }
    }

    // ----------------------------------------------------------------- strip

    private static void drawScoreStrip(TacticalUiKit kit, MinecraftClient client, MatchStateS2CPacket match) {
        List<ScoreboardS2CPacket.Row> rows = ClientGameState.scoreboard() == null
                ? List.of()
                : ClientGameState.scoreboard().rows();
        List<ScoreboardS2CPacket.Row> alpha = teamRows(rows, "ALPHA");
        List<ScoreboardS2CPacket.Row> bravo = teamRows(rows, "BRAVO");

        // The video’s head strip sits on two flat team bands, not floating tiles.
        kit.rule(0, 0, 640, 72, 0x8023445C);
        kit.rule(640, 0, 640, 72, 0x803D2528);

        drawFaces(kit, client, alpha, ALPHA_FACE_RIGHT, true, TacticalUiKit.ATTACKERS);
        drawFaces(kit, client, bravo, BRAVO_FACE_LEFT, false, TacticalUiKit.DEFENDERS);

        drawTile(kit, ALPHA_TILE_X, match.attackerScore(), TacticalUiKit.ATTACKERS);
        drawTile(kit, BRAVO_TILE_X, match.defenderScore(), TacticalUiKit.DEFENDERS);

        kit.textCentered(HudState.clockText(match.timerSeconds()), 640, 12, CLOCK_SCALE,
                match.timerSeconds() <= 15 ? TacticalUiKit.DANGER : TacticalUiKit.TEXT);
        kit.textCentered(Integer.toString(match.aliveAttackers()), 588, 54, TacticalUiKit.FONT_SECTION,
                TacticalUiKit.TEXT);
        kit.textCentered(Integer.toString(match.aliveDefenders()), 692, 54, TacticalUiKit.FONT_SECTION,
                TacticalUiKit.TEXT);
    }

    private static void drawTile(TacticalUiKit kit, int x, int score, int colour) {
        TacticalUiKit.Rect rect = new TacticalUiKit.Rect(x, TILE_Y, TILE_WIDTH, TILE_HEIGHT);
        kit.panel(rect, 0xC8101419, colour, colour);
        kit.textCentered(Integer.toString(score), rect.centerX(), TILE_Y + 12,
                TacticalUiKit.FONT_NUMBER, TacticalUiKit.TEXT);
    }

    /** Six 22 px heads per side, the first at {@code anchorX} growing inwards. */
    private static void drawFaces(TacticalUiKit kit, MinecraftClient client, List<ScoreboardS2CPacket.Row> rows,
                                  int anchorX, boolean rightAligned, int teamColour) {
        int count = Math.min(6, rows.size());
        for (int index = 0; index < 6; index++) {
            int x = rightAligned
                    ? anchorX - FACE_SIZE - index * (FACE_SIZE + FACE_PAD)
                    : anchorX + index * (FACE_SIZE + FACE_PAD);
            TacticalUiKit.Rect slot = new TacticalUiKit.Rect(x, 8, FACE_SIZE, FACE_SIZE);
            if (index >= count) {
                kit.panel(slot, 0x60000000, 0x402E3B4A, 0);
                continue;
            }
            ScoreboardS2CPacket.Row row = rows.get(index);
            kit.panel(slot, 0xC8101419, teamColour, 0);
            if (!drawFace(kit, client, row, slot)) {
                kit.textCentered(initial(row.name()), slot.centerX(), slot.y() + 6,
                        TacticalUiKit.FONT_SECTION, teamColour);
            }
        }
    }

    /** Draws the player's skin face when the client knows it; false when it does not. */
    private static boolean drawFace(TacticalUiKit kit, MinecraftClient client, ScoreboardS2CPacket.Row row,
                                    TacticalUiKit.Rect slot) {
        return HudFaces.drawSkin(kit, client, row.playerId(), slot.x() + 3, slot.y() + 3, 16.0F);
    }

    private static List<ScoreboardS2CPacket.Row> teamRows(List<ScoreboardS2CPacket.Row> rows, String team) {
        List<ScoreboardS2CPacket.Row> result = new ArrayList<>(6);
        for (ScoreboardS2CPacket.Row row : rows) {
            if (team.equalsIgnoreCase(row.team())) {
                result.add(row);
            }
        }
        return result;
    }

    // ------------------------------------------------------------- objective

    private static void drawObjective(TacticalUiKit kit, MatchStateS2CPacket match) {
        boolean attackers = "ALPHA".equals(match.team());
        boolean defenders = "BRAVO".equals(match.team());
        String label = attackers ? "ATTACK" : defenders ? "DEFEND" : "SPECTATE";
        int accent = attackers ? TacticalUiKit.ATTACKERS
                : defenders ? TacticalUiKit.DEFENDERS : TacticalUiKit.TEXT_DIM;
        String line = attackers ? "Rescue the hostage."
                : defenders ? "Stop the extraction." : "Spectating.";
        kit.text(match.mapId().isBlank() ? "MATCH" : match.mapId().toUpperCase(), 50, 14,
                TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
        kit.text("HOSTAGE RESCUE", 50, 30, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);
        kit.chip(new TacticalUiKit.Rect(50, 50, 226, 40), label, accent);
        kit.text(line, 50, 96, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);
    }

    private static void drawRoundBanner(TacticalUiKit kit, MatchStateS2CPacket match) {
        kit.rule(500, 138, 280, 3, TacticalUiKit.ACCENT);
        kit.textCentered("TIME: " + HudState.clockText(match.timerSeconds()), 640, 148,
                TacticalUiKit.FONT_NUMBER, TacticalUiKit.TEXT);
        kit.textCentered("HOSTAGE RESCUE", 640, 180, TacticalUiKit.FONT_SECTION,
                TacticalUiKit.TEXT_MUTED);
        kit.rule(500, 200, 280, 1, 0x802FA8FF);
    }

    private static void drawStreak(TacticalUiKit kit, HudState hud) {
        if (hud.localStreak() > 0) {
            kit.textRight("STREAK " + hud.localStreak(), FEED_RIGHT, 122,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);
        }
        if (!hud.bannerVisible()) {
            return;
        }
        int colour = switch (hud.bannerTier()) {
            case 5 -> TacticalUiKit.WARNING;
            case 3 -> TacticalUiKit.SUCCESS;
            default -> TacticalUiKit.ACCENT;
        };
        float age = Math.max(0, hud.bannerAge()) / (float) HudState.BANNER_LIFETIME_TICKS;
        int textColour = TacticalUiKit.withAlpha(colour, 1.0F - Math.max(0.0F, (age - 0.75F) * 4.0F));
        kit.rule(520, 210, 240, 2, TacticalUiKit.withAlpha(colour, 0.5F));
        kit.textCentered(hud.bannerText(), 640, 218, TacticalUiKit.FONT_TITLE, textColour);
        kit.rule(520, 236, 240, 2, TacticalUiKit.withAlpha(colour, 0.5F));
    }

    private static void drawFeed(TacticalUiKit kit, HudState hud) {
        int y = FEED_TOP;
        for (HudState.FeedLine line : hud.feed()) {
            String joiner = line.headshot() ? "  HS  " : "  >  ";
            String whole = line.killer() + joiner + line.victim();
            float width = kit.textWidth(whole, TacticalUiKit.FONT_BODY);
            float x = FEED_RIGHT - width;
            float alpha = 1.0F - Math.max(0.0F,
                    (line.ageTicks() - HudState.FEED_LIFETIME_TICKS * 0.7F)
                            / (HudState.FEED_LIFETIME_TICKS * 0.3F));
            kit.rule(x - 4, y - 2, width + 8, 12, TacticalUiKit.withAlpha(0xB0000000, alpha));
            kit.text(line.killer(), x, y, TacticalUiKit.FONT_BODY,
                    TacticalUiKit.withAlpha(teamColour(line.killerTeam()), alpha));
            x += kit.textWidth(line.killer(), TacticalUiKit.FONT_BODY);
            kit.text(joiner, x, y, TacticalUiKit.FONT_BODY,
                    TacticalUiKit.withAlpha(line.headshot() ? TacticalUiKit.WARNING : TacticalUiKit.TEXT_DIM, alpha));
            x += kit.textWidth(joiner, TacticalUiKit.FONT_BODY);
            kit.text(line.victim(), x, y, TacticalUiKit.FONT_BODY,
                    TacticalUiKit.withAlpha(teamColour(line.victimTeam()), alpha));
            y += FEED_STEP;
        }
    }

    // ---------------------------------------------------------- health, ammo

    private static void drawHealth(TacticalUiKit kit, PlayerEntity player) {
        float health = Math.max(0.0F, player.getHealth());
        float max = Math.max(1.0F, player.getMaxHealth());
        int hearts = Math.min(10, Math.max(1, (int) Math.ceil(max / 2.0F)));
        for (int index = 0; index < hearts; index++) {
            float fill = Math.max(0.0F, Math.min(1.0F, (health - index * 2.0F) / 2.0F));
            drawHeart(kit, HEART_X + index * HEART_STEP, HEART_Y, fill);
        }
        for (int index = 0; index < 10; index++) {
            TacticalUiKit.Rect plate = new TacticalUiKit.Rect(ARMOUR_X + index * 8, HEART_Y + 4, 7, 5);
            kit.rule(plate.x(), plate.y(), plate.width(), plate.height(), 0xFF4A5866);
        }
    }

    /** A 9x9 kit heart filled from the left: empty, half or full. */
    private static void drawHeart(TacticalUiKit kit, float x, float y, float fill) {
        int empty = 0xFF3A2428;
        int full = 0xFFE24B4B;
        rectHeart(kit, x, y, empty);
        if (fill <= 0.0F) {
            return;
        }
        float width = fill >= 0.99F ? 9.0F : 4.5F;
        kit.rule(x, y + 2, width, 3, full);
        kit.rule(x + Math.min(width, 5.0F), y + 5, Math.max(0.0F, width - 5.0F), 2, full);
    }

    private static void rectHeart(TacticalUiKit kit, float x, float y, int colour) {
        kit.rule(x, y + 2, 4, 3, colour);
        kit.rule(x + 5, y + 2, 4, 3, colour);
        kit.rule(x + 1, y + 5, 7, 2, colour);
        kit.rule(x + 3, y + 7, 3, 1, colour);
    }

    private static void drawAmmo(TacticalUiKit kit, PlayerEntity player) {
        ItemStack stack = player.getMainHandStack();
        if (stack.isEmpty()) {
            return;
        }
        String name = stack.getName().getString().toUpperCase();
        kit.textRight(name, FEED_RIGHT, 636, TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT_MUTED);

        NbtCompound nbt = stack.getNbt();
        int magazine = nbt != null && nbt.contains("AmmoCount") ? nbt.getInt("AmmoCount") : -1;
        int reserve = nbt != null && nbt.contains("Reserve") ? nbt.getInt("Reserve") : -1;
        if (magazine < 0) {
            return;
        }
        kit.textRight(HudState.magazineText(magazine), FEED_RIGHT, 650, 2.0F,
                magazine <= 0 ? TacticalUiKit.DANGER : TacticalUiKit.TEXT);
        if (reserve >= 0) {
            kit.textRight(HudState.reserveText(reserve), FEED_RIGHT, 672,
                    TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT_MUTED);
        }
    }

    // -------------------------------------------------- crosshair, hit marker

    private static void drawCrosshair(TacticalUiKit kit, HudState hud) {
        kit.crosshair(640, 360, 2.0F, 3.0F, 6.0F, TacticalUiKit.TEXT);
        if (!hud.hitActive()) {
            return;
        }
        float remaining = 1.0F - Math.min(1.0F, hud.hitAge() / (float) HudState.HIT_LIFETIME_TICKS);
        float size = 4.0F + remaining * 5.0F;
        int colour = hud.hitHeadshot() || hud.hitKilled() ? TacticalUiKit.DANGER : TacticalUiKit.TEXT;
        kit.hitmarker(640, 360, size, colour);
    }

    private static int teamColour(String team) {
        if (team == null) {
            return TacticalUiKit.TEXT_MUTED;
        }
        return switch (team.toUpperCase()) {
            case "ALPHA" -> TacticalUiKit.ATTACKERS;
            case "BRAVO" -> TacticalUiKit.DEFENDERS;
            default -> TacticalUiKit.TEXT_MUTED;
        };
    }

    private static String initial(String name) {
        return name == null || name.isBlank() ? "?" : name.substring(0, 1).toUpperCase();
    }

    private TacticalHud() {
    }
}
