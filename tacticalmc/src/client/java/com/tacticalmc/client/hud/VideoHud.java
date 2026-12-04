package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.hud.HudState;
import com.tacticalmc.hud.KillcamPlayback;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

import java.util.ArrayList;
import java.util.List;

/**
 * The video-style in-match HUD. It keeps the reference footage's silhouette:
 * heads run edge-to-edge across a narrow top strip, the round clock sits in
 * the middle, the objective is a quiet lower-left card and the kill feed lives
 * under the right side of the strip. Vanilla owns the hearts, hotbar and
 * crosshair in this mode, so this class deliberately draws none of them.
 */
@Environment(EnvType.CLIENT)
public final class VideoHud {
    private static final int STRIP_HEIGHT = 58;
    private static final int FACE = 56;
    private static final int FACE_GAP = 2;
    private static final int LEFT_FACE_X = 150;
    private static final int RIGHT_FACE_RIGHT = 1130;
    private static final int SCORE_WIDTH = 46;
    private static final int SCORE_HEIGHT = 52;
    private static final int SCORE_Y = 8;
    private static final int SCORE_LEFT = 528;
    private static final int SCORE_RIGHT = 752;
    private static final int FEED_RIGHT = 1248;
    private static final int FEED_TOP = 68;

    /** Bottom-left hearts, above the hotbar, as the footage stacks them. */
    private static final int HEART_X = 32;
    private static final int HEART_Y = 660;
    private static final int HEART_STEP = 10;
    private static final int ARMOUR_X = 136;
    /** The nine-slot hotbar under the hearts. */
    private static final int HOTBAR_X = 32;
    private static final int HOTBAR_Y = 676;
    private static final int HOTBAR_SIZE = 22;
    private static final int HOTBAR_STEP = 23;
    private static final int HOTBAR_SLOTS = 9;
    /** Magazine and reserve, to the right of the hotbar. */
    private static final int AMMO_X = 254;
    private static final int AMMO_Y = 676;

    static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) {
            return;
        }
        if (client.options.hudHidden || client.currentScreen != null) {
            return;
        }
        MatchStateS2CPacket match = ClientGameState.match();
        if (match == null || ClientGameState.cinematicPhase()) {
            return;
        }
        HudState hud = ClientGameState.hud();
        List<ScoreboardS2CPacket.Row> rows = ClientGameState.scoreboard() == null
                ? List.of()
                : ClientGameState.scoreboard().rows();
        List<ScoreboardS2CPacket.Row> alpha = teamRows(rows, "ALPHA");
        List<ScoreboardS2CPacket.Row> bravo = teamRows(rows, "BRAVO");

        try (TacticalUiKit kit = TacticalUiKit.begin(context, context.getScaledWindowWidth(),
                context.getScaledWindowHeight())) {
            drawStrip(kit, client, match, alpha, bravo);
            drawObjective(kit, match);
            drawStatus(kit, client);
            // The roster panel owns the middle of the screen while TAB is held;
            // its own rows would otherwise show the feed and banner through the
            // translucent panel.
            if (!client.options.playerListKey.isPressed()) {
                drawFeed(kit, hud);
                // The round notice and the unlock notice share the centre line, so
                // only one of them is ever up.
                if (hud.roundBannerVisible()) {
                    drawNotice(kit, match);
                } else {
                    drawStreak(kit, hud);
                }
                if (hud.hitActive()) {
                    drawHitmarker(kit, hud);
                }
            }
        }
    }

    private static void drawStrip(TacticalUiKit kit, MinecraftClient client, MatchStateS2CPacket match,
                                  List<ScoreboardS2CPacket.Row> alpha, List<ScoreboardS2CPacket.Row> bravo) {
        // The reference floats the heads straight on the scene: no full-width
        // bar, only a tinted cell behind each head and a small scrim behind the
        // score cluster so the clock stays legible over a bright sky.
        for (int index = 0; index < 6; index++) {
            drawFaceSlot(kit, client, alpha, index, LEFT_FACE_X + index * (FACE + FACE_GAP),
                    0, TacticalUiKit.ATTACKERS);
            drawFaceSlot(kit, client, bravo, index,
                    RIGHT_FACE_RIGHT - FACE - index * (FACE + FACE_GAP), 0,
                    TacticalUiKit.DEFENDERS);
        }
        drawScore(kit, SCORE_LEFT, match.attackerScore());
        drawScore(kit, SCORE_RIGHT, match.defenderScore());
        drawClock(kit, HudState.clockText(match.timerSeconds()),
                match.timerSeconds() <= 15 ? TacticalUiKit.DANGER : TacticalUiKit.TEXT);
    }

    /**
     * The footage's round clock: big numerals inside a dark edge, the same
     * treatment the player names get, so the clock still reads over a bright sky.
     */
    private static void drawClock(TacticalUiKit kit, String text, int colour) {
        int edge = 0xF00A0E12;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx == 0 && dy == 0) {
                    continue;
                }
                kit.textCentered(text, 640 + dx * 2.0F, 6 + dy * 2.0F,
                        TacticalUiKit.FONT_VIDEO_DISPLAY, edge);
            }
        }
        kit.textCentered(text, 640, 6, TacticalUiKit.FONT_VIDEO_DISPLAY, colour);
    }

    /**
     * A tall flat-grey tile with the digit filling it, the reference's score
     * plate. The team colour is carried by the head cells, not the tile.
     */
    private static void drawScore(TacticalUiKit kit, int centre, int score) {
        kit.rule(centre - SCORE_WIDTH / 2, SCORE_Y, SCORE_WIDTH, SCORE_HEIGHT, 0xCC5B6064);
        kit.textCentered(Integer.toString(score), centre, SCORE_Y + 9, 4.2F, TacticalUiKit.TEXT);
    }

    private static void drawFaceSlot(TacticalUiKit kit, MinecraftClient client,
                                     List<ScoreboardS2CPacket.Row> rows, int index,
                                     int x, int y, int teamColor) {
        TacticalUiKit.Rect slot = new TacticalUiKit.Rect(x, y, FACE, FACE);
        kit.rule(slot.x(), slot.y(), slot.width(), slot.height(),
                TacticalUiKit.withAlpha(teamColor, 0.34F));
        if (index >= rows.size()) {
            kit.textCentered("+", slot.centerX(), slot.y() + 23, TacticalUiKit.FONT_VIDEO_SECTION,
                    0x665E6D73);
            return;
        }
        ScoreboardS2CPacket.Row row = rows.get(index);
        HudFaces.drawFace(kit, client, row.playerId(), slot.x() + 1, slot.y() + 1, FACE - 2);
    }

    private static void drawObjective(TacticalUiKit kit, MatchStateS2CPacket match) {
        boolean attackers = "ALPHA".equals(match.team());
        boolean defenders = "BRAVO".equals(match.team());
        String side = attackers ? "ATTACK" : defenders ? "DEFEND" : "SPECTATE";
        int color = attackers ? TacticalUiKit.ATTACKERS
                : defenders ? TacticalUiKit.DEFENDERS : TacticalUiKit.TEXT_DIM;
        // Top-left under the head strip: the bottom-left corner belongs to the
        // hearts and the hotbar in the reference.
        TacticalUiKit.Rect card = new TacticalUiKit.Rect(24, 72, 250, 78);
        kit.rule(card.x(), card.y(), card.width(), card.height(), 0xB0101519);
        kit.rule(card.x(), card.y(), 4, card.height(), color);
        kit.text(match.mapId().isBlank() ? "MATCH" : match.mapId().toUpperCase(), card.x() + 14,
                card.y() + 7, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT);
        kit.text("HOSTAGE RESCUE", card.x() + 14, card.y() + 23, TacticalUiKit.FONT_VIDEO_BODY,
                TacticalUiKit.TEXT_MUTED);
        kit.text(side, card.x() + 14, card.y() + 41, TacticalUiKit.FONT_VIDEO_SECTION, color);
        kit.text(HudState.objectiveLine(match, ClientGameState.objective()),
                card.x() + 14, card.y() + 60, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_MUTED);
    }

    // --------------------------------------------------- hearts, hotbar, ammo

    /**
     * The footage's bottom-left cluster: ten hearts with the armour row beside
     * them, then the nine-slot hotbar with the live magazine and reserve to its
     * right. Vanilla's centered hotbar and status bars are cancelled for this mode
     * by {@code InGameHudMixin}, so this is the only cluster down there.
     */
    private static void drawStatus(TacticalUiKit kit, MinecraftClient client) {
        if (client.player == null) {
            return;
        }
        drawHearts(kit, client.player);
        drawHotbar(kit, client.player);
        drawAmmo(kit, client.player);
    }

    private static void drawHotbar(TacticalUiKit kit, PlayerEntity player) {
        for (int index = 0; index < HOTBAR_SLOTS; index++) {
            float x = HOTBAR_X + index * HOTBAR_STEP;
            boolean held = player.getInventory().selectedSlot == index;
            kit.rule(x, HOTBAR_Y, HOTBAR_SIZE, HOTBAR_SIZE, held ? 0xE0242C33 : 0x9921262B);
            int edge = held ? 0xFFE8F4EF : 0x666E7A84;
            kit.rule(x, HOTBAR_Y, HOTBAR_SIZE, 1, edge);
            kit.rule(x, HOTBAR_Y + HOTBAR_SIZE - 1, HOTBAR_SIZE, 1, edge);
            kit.rule(x, HOTBAR_Y, 1, HOTBAR_SIZE, edge);
            kit.rule(x + HOTBAR_SIZE - 1, HOTBAR_Y, 1, HOTBAR_SIZE, edge);
            ItemStack stack = player.getInventory().getStack(index);
            if (stack.isEmpty()) {
                continue;
            }
            kit.context().drawItem(stack, Math.round(x + 3), Math.round(HOTBAR_Y + 3));
            if (stack.getCount() > 1) {
                kit.textRight(Integer.toString(stack.getCount()), x + HOTBAR_SIZE - 2,
                        HOTBAR_Y + 11, 1.0F, TacticalUiKit.TEXT);
            }
        }
    }

    private static void drawHearts(TacticalUiKit kit, PlayerEntity player) {
        float health = Math.max(0.0F, player.getHealth());
        for (int index = 0; index < 10; index++) {
            float fill = Math.max(0.0F, Math.min(1.0F, (health - index * 2.0F) / 2.0F));
            drawHeart(kit, HEART_X + index * HEART_STEP, HEART_Y, fill);
        }
        // The armour plates sit where the footage puts them, right of the hearts.
        for (int index = 0; index < 10; index++) {
            kit.rule(ARMOUR_X + index * 8, HEART_Y + 4, 7, 4, 0xFF4A5866);
        }
    }

    /** A 9x9 kit heart filled from the left: empty, half or full. */
    private static void drawHeart(TacticalUiKit kit, float x, float y, float fill) {
        rectHeart(kit, x, y, 0xFF3A2428);
        if (fill <= 0.0F) {
            return;
        }
        int full = 0xFFE24B4B;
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

    /**
     * The magazine and reserve from the held gun's {@code AmmoCount} NBT, which
     * the CGM fork writes; nothing is drawn for an item that carries neither.
     */
    private static void drawAmmo(TacticalUiKit kit, PlayerEntity player) {
        ItemStack stack = player.getMainHandStack();
        if (stack.isEmpty()) {
            return;
        }
        NbtCompound nbt = stack.getNbt();
        int magazine = nbt != null && nbt.contains("AmmoCount") ? nbt.getInt("AmmoCount") : -1;
        int reserve = nbt != null && nbt.contains("Reserve") ? nbt.getInt("Reserve") : -1;
        if (magazine < 0) {
            return;
        }
        kit.text(HudState.magazineText(magazine), AMMO_X, AMMO_Y, 2.4F,
                magazine <= 0 ? TacticalUiKit.DANGER : TacticalUiKit.TEXT);
        if (reserve >= 0) {
            kit.text(HudState.reserveText(reserve), AMMO_X, AMMO_Y + 20,
                    TacticalUiKit.FONT_VIDEO_SECTION, TacticalUiKit.TEXT_MUTED);
        }
    }

    private static void drawFeed(TacticalUiKit kit, HudState hud) {
        int y = FEED_TOP;
        for (HudState.FeedLine line : hud.feed()) {
            float alpha = 1.0F - Math.max(0.0F,
                    (line.ageTicks() - HudState.FEED_LIFETIME_TICKS * 0.7F)
                            / (HudState.FEED_LIFETIME_TICKS * 0.3F));
            float killerWidth = kit.textWidth(line.killer(), TacticalUiKit.FONT_VIDEO_BODY) + 12;
            float victimWidth = kit.textWidth(line.victim(), TacticalUiKit.FONT_VIDEO_BODY) + 12;
            float iconWidth = 24;
            // The footage names the weapon the kill was made with, after the two
            // plates; an unknown id simply leaves the gap out.
            String weapon = KillcamPlayback.weaponLabel(line.weaponId());
            float weaponWidth = weapon.isEmpty()
                    ? 0.0F
                    : kit.textWidth(weapon, TacticalUiKit.FONT_VIDEO_BODY) + 8.0F;
            float x = FEED_RIGHT - killerWidth - iconWidth - victimWidth - weaponWidth;

            kit.rule(x, y - 3, killerWidth, 15,
                    TacticalUiKit.withAlpha(teamPlate(line.killerTeam(), true), alpha));
            kit.text(line.killer(), x + 6, y, TacticalUiKit.FONT_VIDEO_BODY,
                    TacticalUiKit.withAlpha(TacticalUiKit.TEXT, alpha));
            x += killerWidth;
            drawWeaponGlyph(kit, x + 5, y + 1, line.headshot(), alpha);
            x += iconWidth;
            kit.rule(x, y - 3, victimWidth, 15,
                    TacticalUiKit.withAlpha(teamPlate(line.victimTeam(), false), alpha));
            kit.text(line.victim(), x + 6, y, TacticalUiKit.FONT_VIDEO_BODY,
                    TacticalUiKit.withAlpha(TacticalUiKit.TEXT, alpha));
            x += victimWidth;
            if (!weapon.isEmpty()) {
                kit.text(weapon, x + 4, y, TacticalUiKit.FONT_VIDEO_BODY,
                        TacticalUiKit.withAlpha(TacticalUiKit.TEXT_DIM, alpha));
            }
            y += 18;
        }
    }

    private static int teamPlate(String team, boolean killer) {
        if ("ALPHA".equalsIgnoreCase(team)) {
            return killer ? 0xE02C6684 : 0xE0285D79;
        }
        if ("BRAVO".equalsIgnoreCase(team)) {
            return killer ? 0xE06A3034 : 0xE0602A2E;
        }
        return 0xE025292B;
    }

    /** A compact rifle silhouette between the two name plates. */
    private static void drawWeaponGlyph(TacticalUiKit kit, float x, float y, boolean headshot,
                                        float alpha) {
        int colour = TacticalUiKit.withAlpha(headshot ? TacticalUiKit.WARNING : TacticalUiKit.TEXT,
                alpha);
        kit.rule(x, y + 2, 14, 3, colour);
        kit.rule(x + 11, y + 1, 4, 2, colour);
        kit.rule(x + 3, y + 5, 4, 2, colour);
        kit.rule(x + 4, y + 7, 2, 4, colour);
    }

    private static void drawNotice(TacticalUiKit kit, MatchStateS2CPacket match) {
        kit.rule(438, 142, 404, 2, 0xAA4FE0FF);
        kit.textCentered("ROUND " + match.round(), 640, 152, TacticalUiKit.FONT_VIDEO_DISPLAY,
                TacticalUiKit.TEXT);
        kit.textCentered("HOSTAGE RESCUE", 640, 202, TacticalUiKit.FONT_VIDEO_SECTION,
                TacticalUiKit.TEXT_MUTED);
        kit.rule(438, 224, 404, 1, 0x664FE0FF);
    }

    private static void drawStreak(TacticalUiKit kit, HudState hud) {
        if (!hud.bannerVisible()) {
            return;
        }
        int color = switch (hud.bannerTier()) {
            case 5 -> TacticalUiKit.WARNING;
            case 3 -> TacticalUiKit.SUCCESS;
            default -> TacticalUiKit.ACCENT;
        };
        float age = Math.max(0, hud.bannerAge()) / (float) HudState.BANNER_LIFETIME_TICKS;
        float alpha = 1.0F - Math.max(0.0F, (age - 0.78F) * 4.0F);
        int text = TacticalUiKit.withAlpha(color, alpha);
        String label = hud.bannerText().toUpperCase();
        float textWidth = kit.textWidth(label, TacticalUiKit.FONT_VIDEO_TITLE);
        float total = 28 + 10 + textWidth;
        float x = 640 - total / 2.0F;
        // The reference unlock notice is an icon plus a single wordmark, not a
        // boxed card: a small drone glyph sits immediately left of the text.
        drawDroneGlyph(kit, x, 106, text);
        kit.text(label, x + 38, 110, TacticalUiKit.FONT_VIDEO_TITLE, text);
    }

    private static void drawDroneGlyph(TacticalUiKit kit, float x, float y, int colour) {
        kit.rule(x + 8, y + 8, 12, 8, colour);
        kit.rule(x + 10, y + 6, 8, 2, colour);
        kit.rule(x, y + 6, 6, 2, colour);
        kit.rule(x + 22, y + 6, 6, 2, colour);
        kit.rule(x + 2, y + 3, 2, 4, colour);
        kit.rule(x + 24, y + 3, 2, 4, colour);
        kit.rule(x + 11, y + 16, 6, 2, colour);
    }

    private static void drawHitmarker(TacticalUiKit kit, HudState hud) {
        float remaining = 1.0F - Math.min(1.0F, hud.hitAge() / (float) HudState.HIT_LIFETIME_TICKS);
        int color = hud.hitHeadshot() || hud.hitKilled() ? TacticalUiKit.DANGER : TacticalUiKit.TEXT;
        kit.hitmarker(640, 360, 4.0F + remaining * 5.0F, color);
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

    private VideoHud() {
    }
}
