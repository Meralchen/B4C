package com.tacticalmc.ui.screen;

import com.tacticalmc.client.ClientUiSettings;
import com.tacticalmc.network.ClientPacketHandler;
import com.tacticalmc.network.packet.c2s.ReadyC2SPacket;
import com.tacticalmc.network.packet.c2s.SelectLoadoutC2SPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutStateS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.ui.TacticalUiKit;
import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.client.hud.HudFaces;
import com.tacticalmc.loadout.CgmBridge;
import com.tacticalmc.loadout.GameClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The loadout screen, drawn entirely with {@link TacticalUiKit}: five class rows
 * on the left, the chosen class's Primary / Secondary / Gadgets panels in the
 * middle, the operator card and the READY button on the right, and the round
 * clock in the corner.
 *
 * <p>Every class and weapon name comes from {@code LoadoutOptionsS2CPacket}, so
 * nothing here hardcodes a CGM id; an id that is not in the item registry is
 * shown as its raw id rather than disappearing. Clicking a weapon row in the
 * Primary or Secondary panel sends {@link SelectLoadoutC2SPacket} with that slot
 * replaced and the other slots kept; a class click (or keys 1–5) keeps the
 * player's gun picks when the new class offers them. The READY button toggles
 * {@link ReadyC2SPacket}. The server's {@code LoadoutStateS2CPacket} is what
 * highlights the class, the two guns and the ready count, so the screen never
 * claims a choice the server refused.
 *
 * <p>The screen opens by itself when the match enters LOADOUT and closes when
 * the round goes live; ESC closes it early without leaving the match.
 */
@Environment(EnvType.CLIENT)
public final class TacticalLoadoutScreen extends Screen {
    private static final int TITLE_X = 560;
    private static final int TITLE_Y = 26;

    private static final int ROW_X = 53;
    private static final int ROW_Y = 168;
    private static final int ROW_WIDTH = 348;
    private static final int ROW_HEIGHT = 90;
    private static final int ROW_STEP = 107;

    private static final int PANEL_X = 473;
    private static final int PANEL_WIDTH = 327;
    private static final int PRIMARY_Y = 168;
    private static final int PRIMARY_HEIGHT = 160;
    private static final int SECONDARY_Y = 344;
    private static final int SECONDARY_HEIGHT = 160;
    private static final int GADGET_Y = 520;
    private static final int GADGET_HEIGHT = 115;

    private static final int CARD_X = 826;
    private static final int CARD_Y = 168;
    private static final int CARD_WIDTH = 406;
    private static final int CARD_HEIGHT = 467;
    private static final int READY_X = 846;
    private static final int READY_Y = 574;
    private static final int READY_WIDTH = 366;
    private static final int READY_HEIGHT = 44;

    private static final int CHIP_X = 50;
    private static final int CHIP_Y = 84;
    private static final int CHIP_WIDTH = 226;
    private static final int CHIP_HEIGHT = 40;

    private static final TacticalUiKit.Rect READY_BUTTON =
            new TacticalUiKit.Rect(READY_X, READY_Y, READY_WIDTH, READY_HEIGHT);

    /** The operator model: a copy of the player, because the real one is a
     * spectator during the loadout and spectators are not rendered. */
    private AbstractClientPlayerEntity videoPreview;
    private UUID videoPreviewId;

    public TacticalLoadoutScreen() {
        super(Text.literal("Loadout"));
    }

    @Override
    protected void init() {
        // No widgets: every element is drawn by TacticalUiKit.
    }

    /**
     * The round's clock is the server's: when it reaches LIVE the screen has to
     * be gone, even if no READY was pressed, or a player who did not pick in
     * time keeps staring at the loadout while the round is already running.
     */
    @Override
    public void tick() {
        MatchStateS2CPacket match = ClientGameState.match();
        if (match == null || !"LOADOUT".equals(match.phase())) {
            close();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // The loadout is its own front end: the player is out of the round, so
        // no world, HUD or hotbar may show through, not even in the letterbox
        // bars a non-16:9 window gets around the 1280x720 canvas.
        context.fill(0, 0, this.width, this.height, 0xFF05080A);
        if (ClientUiSettings.video()) {
            renderVideo(context, mouseX, mouseY);
        } else {
            renderNative(context, mouseX, mouseY);
        }
    }

    /** The original B4C panel interface, unchanged behind the UI-style setting. */
    private void renderNative(DrawContext context, int mouseX, int mouseY) {
        LoadoutView view = view();
        List<TacticalUiKit.Rect> rows = rowRects(view.rows().size());
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            TacticalUiKit.Canvas canvas = kit.canvas();
            kit.dim(TacticalUiKit.BACKDROP);
            kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, 4, TacticalUiKit.ACCENT);

            drawHeader(kit, view);
            drawClassRows(kit, view, rows, canvas, mouseX, mouseY);
            drawWeaponPanels(kit, view);
            drawOperatorCard(kit, view, mouseX, mouseY);

            int readyColor = view.timerLow() ? TacticalUiKit.DANGER : TacticalUiKit.TEXT_MUTED;
            kit.button(READY_BUTTON, view.readyLabel(),
                    buttonState(READY_BUTTON, canvas, mouseX, mouseY),
                    view.ready() ? TacticalUiKit.SUCCESS : TacticalUiKit.ACCENT);

            kit.text("1–5 SELECT CLASS   ·   R READY   ·   ESC CLOSE", 48, 690,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            kit.textRight("CLASS KEPT BETWEEN ROUNDS", 1232, 690,
                    TacticalUiKit.FONT_BODY, readyColor);
        }
    }

    /**
     * The video-style loadout: one cinematic frame instead of the panel grid.
     * The forest art is the same asset used by the loading screen, darkened so
     * the white type and the class cards stay readable.
     */
    private void renderVideo(DrawContext context, int mouseX, int mouseY) {
        LoadoutView view = view();
        List<TacticalUiKit.Rect> rows = videoRowRects(view.rows().size());
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            TacticalUiKit.Canvas canvas = kit.canvas();
            drawVideoBackdrop(kit);
            drawVideoHeader(kit, view);
            drawVideoClassRows(kit, view, rows, canvas, mouseX, mouseY);
            drawVideoWeaponPanels(kit, view, canvas, mouseX, mouseY);
            drawVideoOperator(kit, view, mouseX, mouseY);

            boolean hovered = VIDEO_READY.contains(canvas, mouseX, mouseY);
            int fill = hovered ? 0xFFFFFFFF : view.ready() ? 0xFFE7F3F3 : 0xFFE9E9E9;
            kit.panel(VIDEO_READY, fill, 0xFFFFFFFF, 0);
            kit.textCentered(view.readyLabel(), VIDEO_READY.centerX(),
                    VIDEO_READY.y() + 13, TacticalUiKit.FONT_VIDEO_TITLE, 0xFF141A1B);
            kit.text("1–5  CLASS     CLICK  WEAPON     R  READY     ESC  CLOSE", 52, 684,
                    TacticalUiKit.FONT_VIDEO_BODY, 0xCCE8EFEA);
            kit.textRight("CLASS KEPT BETWEEN ROUNDS", 1228, 684,
                    TacticalUiKit.FONT_VIDEO_BODY, view.timerLow() ? TacticalUiKit.DANGER : 0xCCE8EFEA);
        }
    }

    private static final TacticalUiKit.Rect VIDEO_READY =
            new TacticalUiKit.Rect(868, 622, 330, 48);
    private static final TacticalUiKit.Rect VIDEO_PRIMARY =
            new TacticalUiKit.Rect(426, 184, 328, 154);
    private static final TacticalUiKit.Rect VIDEO_SECONDARY =
            new TacticalUiKit.Rect(426, 354, 328, 154);
    private static final TacticalUiKit.Rect VIDEO_GADGETS =
            new TacticalUiKit.Rect(426, 524, 328, 132);
    /** Weapon options a slot lists before the rest are cut off. */
    private static final int MAX_WEAPON_ROWS = 6;
    private static final float WEAPON_ROWS_TOP = 38.0F;
    private static final float WEAPON_ROWS_BOTTOM = 10.0F;
    private static final float WEAPON_ROW_HEIGHT = 26.0F;
    private static final int VIDEO_ROW_X = 52;
    private static final int VIDEO_ROW_Y = 190;
    private static final int VIDEO_ROW_WIDTH = 330;
    private static final int VIDEO_ROW_HEIGHT = 72;
    private static final int VIDEO_ROW_STEP = 88;

    private void drawVideoBackdrop(TacticalUiKit kit) {
        kit.image(TacticalUiKit.asset("textures/ui/lobby_operator.jpg"),
                new TacticalUiKit.Rect(0, 0, TacticalUiKit.CANVAS_WIDTH, TacticalUiKit.CANVAS_HEIGHT));
        kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, TacticalUiKit.CANVAS_HEIGHT, 0x8E071012);
        kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, 6, 0xFF3EA6FF);
        kit.rule(0, 0, 720, TacticalUiKit.CANVAS_HEIGHT, 0x3003090B);
    }

    private void drawVideoHeader(TacticalUiKit kit, LoadoutView view) {
        MatchStateS2CPacket match = ClientGameState.match();
        String team = match == null ? "SPECTATOR" : match.team();
        String side = switch (team) {
            case "ALPHA" -> "ATTACK";
            case "BRAVO" -> "DEFEND";
            default -> "SPECTATE";
        };
        String objective = switch (team) {
            case "ALPHA" -> "Rescue the hostage (J to pick up).";
            case "BRAVO" -> "Stop the extraction.";
            default -> "Spectating.";
        };
        int accent = switch (team) {
            case "ALPHA" -> TacticalUiKit.ATTACKERS;
            case "BRAVO" -> TacticalUiKit.DEFENDERS;
            default -> TacticalUiKit.TEXT_DIM;
        };
        kit.panel(new TacticalUiKit.Rect(52, 46, 174, 46), accent, 0xFFB9D9F6, 0);
        kit.text(side, 68, 56, TacticalUiKit.FONT_VIDEO_TITLE, TacticalUiKit.TEXT);
        kit.rule(196, 55, 18, 3, TacticalUiKit.TEXT);
        kit.rule(204, 47, 3, 19, TacticalUiKit.TEXT);
        kit.text(objective, 52, 102, TacticalUiKit.FONT_VIDEO_SECTION, 0xFFE5E9E7);

        kit.text("LOADOUT", 420, 20, 7.6F, TacticalUiKit.TEXT);
        kit.rule(424, 120, 330, 2, 0xCCFFFFFF);
        kit.textRight(view.timerText(), 1228, 28, TacticalUiKit.FONT_VIDEO_NUMBER,
                view.timerLow() ? TacticalUiKit.DANGER : TacticalUiKit.TEXT);
        String round = match == null
                ? "WAITING FOR MATCH"
                : "ROUND " + match.round() + "  //  " + (match.mapId().isBlank() ? "—" : match.mapId().toUpperCase());
        kit.textRight(round, 1228, 72, TacticalUiKit.FONT_VIDEO_BODY, 0xCCE2E8E5);
    }

    private void drawVideoClassRows(TacticalUiKit kit, LoadoutView view, List<TacticalUiKit.Rect> rows,
                                    TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        for (int index = 0; index < rows.size(); index++) {
            TacticalUiKit.Rect rect = rows.get(index);
            LoadoutView.Row row = view.rows().get(index);
            boolean hovered = rect.contains(canvas, mouseX, mouseY);
            boolean selected = row.selected();
            int fill = selected ? 0xE04D5050 : hovered ? 0xD8434748 : 0xC33B3D3E;
            int border = selected ? 0xFFFFFFFF : hovered ? 0xFFD9DED9 : 0xFF9A9F9E;
            kit.panel(rect, fill, border, 0);
            if (selected) {
                kit.rule(rect.x(), rect.y(), 5, rect.height(), TacticalUiKit.TEXT);
            }
            kit.text(row.label().toUpperCase(), rect.x() + 28, rect.y() + 17,
                    4.4F, selected ? 0xFFFFFFFF : 0xFFE0E3E0);
            // The reference marks the chosen row with the operator's head at its
            // right edge rather than a second line of weapon names.
            if (selected && this.client != null && this.client.player != null) {
                HudFaces.drawFace(kit, this.client, this.client.player.getUuid(),
                        rect.right() - 62, rect.y() + 18, 34);
            }
        }
        if (rows.isEmpty()) {
            kit.panel(new TacticalUiKit.Rect(VIDEO_ROW_X, VIDEO_ROW_Y, VIDEO_ROW_WIDTH, VIDEO_ROW_HEIGHT),
                    0xC33B3D3E, 0xFF9A9F9E, 0);
            kit.text("WAITING FOR THE SERVER'S CLASSES…", VIDEO_ROW_X + 28, VIDEO_ROW_Y + 24,
                    TacticalUiKit.FONT_VIDEO_BODY, 0xCCFFFFFF);
        }
    }

    private void drawVideoWeaponPanels(TacticalUiKit kit, LoadoutView view, TacticalUiKit.Canvas canvas,
                                       int mouseX, int mouseY) {
        LoadoutOptionsS2CPacket options = ClientGameState.loadoutOptions();
        LoadoutOptionsS2CPacket.ClassOption option = option(options, view.selectedId());
        drawVideoWeaponPanel(kit, VIDEO_PRIMARY, "Primary Weapon",
                option == null ? List.of() : option.primaries(), chosenPrimary(option),
                canvas, mouseX, mouseY);
        drawVideoWeaponPanel(kit, VIDEO_SECONDARY, "Secondary Weapon",
                option == null ? List.of() : option.secondaries(), chosenSecondary(option),
                canvas, mouseX, mouseY);
        drawVideoGadgetPanel(kit, VIDEO_GADGETS, option == null ? List.of() : option.gadgets(),
                option == null ? "" : option.classId());
    }

    /**
     * One weapon slot as a list of the ids the server offers: the chosen one
     * carries a bright plate and a marker, every row is clickable.
     */
    private void drawVideoWeaponPanel(TacticalUiKit kit, TacticalUiKit.Rect rect, String title,
                                      List<String> ids, String chosenId, TacticalUiKit.Canvas canvas,
                                      int mouseX, int mouseY) {
        kit.panel(rect, 0xA8171919, 0xFF6D7372, 0);
        kit.text(title, rect.x() + 16, rect.y() + 12, TacticalUiKit.FONT_VIDEO_SECTION, 0xFFFFFFFF);
        kit.rule(rect.x() + 16, rect.y() + 32, rect.width() - 32, 1, 0x80FFFFFF);
        if (ids.isEmpty()) {
            kit.text("Not configured", rect.x() + 16, rect.y() + 52,
                    TacticalUiKit.FONT_VIDEO_BODY, 0xCCBFC7C2);
            return;
        }
        List<TacticalUiKit.Rect> rows = weaponRowRects(rect, ids.size());
        for (int index = 0; index < rows.size(); index++) {
            String id = ids.get(index);
            TacticalUiKit.Rect row = rows.get(index);
            drawVideoWeaponRow(kit, row, id, id.equals(chosenId),
                    row.contains(canvas, mouseX, mouseY));
        }
    }

    /** One weapon line: the chosen plate, the hover plate, a small mark and the name. */
    private void drawVideoWeaponRow(TacticalUiKit kit, TacticalUiKit.Rect row, String id,
                                    boolean chosen, boolean hovered) {
        int fill = chosen ? 0xE6E9EFEC : hovered ? 0xD2474B4C : 0x40101213;
        int border = chosen ? 0xFFFFFFFF : hovered ? 0xFFD9DED9 : 0x336F7574;
        kit.panel(row, fill, border, 0);
        if (chosen) {
            kit.rule(row.x(), row.y(), 4, row.height(), 0xFF3EA6FF);
        }
        int ink = chosen ? 0xFF12181A : 0xFFE9EEEA;
        if (!drawItemModel(kit, id, row.x() + 27, row.centerY() - 11.0F, 1.4F)) {
            drawWeaponGlyph(kit, row.x() + 16, row.centerY(), ink);
        }
        kit.text(itemName(id), row.x() + 52,
                row.centerY() - kit.textHeight(TacticalUiKit.FONT_VIDEO_BODY) / 2.0F,
                TacticalUiKit.FONT_VIDEO_BODY, ink);
    }

    /** Row rectangles inside a weapon panel, shared by the drawing and the clicks. */
    private static List<TacticalUiKit.Rect> weaponRowRects(TacticalUiKit.Rect panel, int count) {
        List<TacticalUiKit.Rect> rows = new ArrayList<>();
        int visible = Math.min(MAX_WEAPON_ROWS, count);
        if (visible <= 0) {
            return rows;
        }
        float top = panel.y() + WEAPON_ROWS_TOP;
        float available = panel.bottom() - WEAPON_ROWS_BOTTOM - top;
        float step = Math.min(WEAPON_ROW_HEIGHT, available / visible);
        for (int index = 0; index < visible; index++) {
            rows.add(new TacticalUiKit.Rect(panel.x() + 10, top + index * step,
                    panel.width() - 20, step - 2));
        }
        return rows;
    }

    /** Both gadgets, side by side, like the reference's two-icon gadget card. */
    private void drawVideoGadgetPanel(TacticalUiKit kit, TacticalUiKit.Rect rect, List<String> ids,
                                      String classId) {
        kit.panel(rect, 0xA8171919, 0xFF6D7372, 0);
        kit.text("Gadgets", rect.x() + 16, rect.y() + 12, TacticalUiKit.FONT_VIDEO_SECTION, 0xFFFFFFFF);
        kit.rule(rect.x() + 16, rect.y() + 32, rect.width() - 32, 1, 0x80FFFFFF);
        if (ids.isEmpty()) {
            kit.text("Not configured", rect.x() + 16, rect.y() + 52,
                    TacticalUiKit.FONT_VIDEO_BODY, 0xCCBFC7C2);
            return;
        }
        int shown = Math.min(2, ids.size());
        float slot = (rect.width() - 32) / (float) shown;
        for (int index = 0; index < shown; index++) {
            String id = ids.get(index);
            float centre = rect.x() + 16 + slot * index + slot / 2.0F;
            if (!drawItemModel(kit, id, centre, rect.y() + 46, 2.0F)) {
                drawGadgetSilhouette(kit, centre, rect.y() + 48, id);
            }
            // The kit is the same table on both sides, so the count shown here
            // is the count the server hands out: two frags, three stuns.
            int count = gadgetCount(classId, index);
            String label = count > 0 ? itemName(id) + "  x" + count : itemName(id);
            kit.textCentered(label, centre, rect.bottom() - 22,
                    TacticalUiKit.FONT_VIDEO_BODY, 0xFFF0F3F0);
        }
    }

    /** Stack size of the class's gadget in {@code index}, or 0 when unknown. */
    private static int gadgetCount(String classId, int index) {
        for (GameClass value : GameClass.values()) {
            if (value.id().equals(classId)) {
                List<GameClass.GadgetStack> stacks = value.gadgets();
                return index >= 0 && index < stacks.size() ? stacks.get(index).count() : 0;
            }
        }
        return 0;
    }

    /** A block-built grenade or stun canister, two per gadget card. */
    private void drawGadgetSilhouette(TacticalUiKit kit, float centre, float top, String id) {
        String lower = id == null ? "" : id.toLowerCase(java.util.Locale.ROOT);
        int white = 0xFFF4F6F3;
        if (lower.contains("stun") || lower.contains("flash") || lower.contains("smoke")) {
            kit.rule(centre - 9, top + 6, 18, 30, white);
            kit.rule(centre - 5, top, 10, 8, white);
            kit.rule(centre - 9, top + 18, 18, 4, 0xFF1B2023);
            return;
        }
        kit.rule(centre - 11, top + 4, 22, 30, white);
        kit.rule(centre - 5, top - 4, 10, 10, white);
        kit.rule(centre + 3, top - 8, 10, 4, white);
    }

    /** A small weapon mark on a weapon row: receiver, barrel and grip. */
    private void drawWeaponGlyph(TacticalUiKit kit, float x, float centreY, int color) {
        kit.rule(x, centreY - 3, 22, 5, color);
        kit.rule(x + 16, centreY + 2, 14, 3, color);
        kit.rule(x + 3, centreY + 2, 4, 8, color);
    }

    /**
     * Draws the weapon's own item model, the way the inventory draws it, centred
     * on {@code centreX}. Returns false when the client does not have the item,
     * so the caller can fall back to the flat glyph.
     */
    private boolean drawItemModel(TacticalUiKit kit, String registryId, float centreX, float top,
                                  float scale) {
        ItemStack stack = CgmBridge.stackForId(registryId);
        if (stack.isEmpty()) {
            return false;
        }
        float width = 16.0F * scale;
        DrawContext context = kit.context();
        context.getMatrices().push();
        context.getMatrices().translate(centreX - width / 2.0F, top, 120.0F);
        context.getMatrices().scale(scale, scale, 1.0F);
        context.drawItem(stack, 0, 0);
        context.getMatrices().pop();
        return true;
    }

    /**
     * The operator: the player's own Minecraft character, drawn the way the
     * inventory screen draws it, with the head following the cursor while the
     * cursor is over it. The old block-built figure stays only as the fallback
     * before a player exists.
     */
    private void drawVideoOperator(TacticalUiKit kit, LoadoutView view, int mouseX, int mouseY) {
        float cx = 1014;
        float feet = 540;
        int size = 195;
        if (!drawPlayerModel(kit, cx, feet, size, mouseX, mouseY)) {
            drawVideoOperatorPlaceholder(kit, cx, feet);
        }
        kit.panel(new TacticalUiKit.Rect(858, 552, 354, 58), 0xE6080B0C, 0xFF697574, 0);
        String name = this.client != null && this.client.player != null
                ? this.client.player.getGameProfile().getName() : "—";
        MatchStateS2CPacket match = ClientGameState.match();
        String team = match == null ? "SPECTATOR" : match.team();
        kit.text(name, 876, 562, TacticalUiKit.FONT_VIDEO_SECTION, 0xFFFFFFFF);
        kit.textRight(team.equals("ALPHA") ? "ATTACKERS" : team.equals("BRAVO") ? "DEFENDERS" : "SPECTATOR",
                1194, 564, TacticalUiKit.FONT_VIDEO_BODY,
                team.equals("ALPHA") ? TacticalUiKit.ATTACKERS
                        : team.equals("BRAVO") ? TacticalUiKit.DEFENDERS : 0xFFD0D8D3);
        kit.text(view.readyText(), 876, 582, TacticalUiKit.FONT_VIDEO_BODY, 0xFFD0D8D3);
    }

    /**
     * A render-only copy of the player, sharing its profile (and so its skin)
     * with the real player but never carrying its spectator state.
     */
    private AbstractClientPlayerEntity videoPreview() {
        UUID id = this.client.player.getUuid();
        if (this.videoPreview == null || !id.equals(this.videoPreviewId)) {
            this.videoPreview = new OtherClientPlayerEntity(this.client.world,
                    this.client.player.getGameProfile());
            // The copy never joins a world; keep its name tag off the frame, since
            // vanilla draws player tags within 64 blocks of the camera.
            this.videoPreview.setCustomNameVisible(false);
            this.videoPreview.setPosition(this.client.player.getX() + 4096.0, this.client.player.getY(),
                    this.client.player.getZ());
            this.videoPreviewId = id;
        }
        return this.videoPreview;
    }

    /**
     * Draws the player's own character with the inventory's preview renderer,
     * upright until the cursor is over it. Returns false when the client has no
     * player to draw, so the caller can fall back to a built figure.
     */
    private boolean drawPlayerModel(TacticalUiKit kit, float cx, float feet, int size,
                                    int mouseX, int mouseY) {
        if (this.client == null || this.client.player == null || this.client.world == null) {
            return false;
        }
        // drawEntity works in the current matrix, which the kit has already
        // scaled to the 1280x720 canvas, so the cursor is converted the same way.
        float localMouseX = (float) ((mouseX - kit.canvas().offsetX()) / kit.canvas().scale());
        float localMouseY = (float) ((mouseY - kit.canvas().offsetY()) / kit.canvas().scale());
        // Only a cursor on the character turns it; anywhere else it stands square
        // to the camera as it does at rest in the inventory. The angles are clamped
        // because drawEntity amplifies them and the model is far bigger than the
        // inventory preview.
        float pivotY = feet - size * 1.5F;
        float reachX = size * 0.75F;
        float reachY = size * 1.25F;
        float dx = cx - localMouseX;
        float dy = pivotY - localMouseY;
        float yaw = 0.0F;
        float pitch = 0.0F;
        if (Math.abs(dx) < reachX && Math.abs(dy) < reachY) {
            yaw = Math.max(-40.0F, Math.min(40.0F, dx * 40.0F / reachX));
            pitch = Math.max(-40.0F, Math.min(40.0F, dy * 40.0F / reachY));
        }
        InventoryScreen.drawEntity(kit.context(), Math.round(cx), Math.round(feet), size,
                yaw, pitch, videoPreview());
        return true;
    }

    /** Block-built stand-in, used only before the client has a player to draw. */
    private void drawVideoOperatorPlaceholder(TacticalUiKit kit, float cx, float feet) {
        float top = feet - 368;
        int blue = 0xFF7CC9F4;
        int blueDark = 0xFF2F76A5;
        int skin = 0xFFC7A27C;
        int hair = 0xFF3B2D2A;
        kit.rule(cx - 42, top, 84, 76, skin);
        kit.rule(cx - 48, top - 10, 96, 24, hair);
        kit.rule(cx - 36, top + 22, 72, 10, 0xFF1A1A1A);
        kit.rule(cx - 44, top + 82, 88, 112, blue);
        kit.rule(cx - 20, top + 92, 40, 82, blueDark);
        kit.rule(cx - 94, top + 88, 40, 104, skin);
        kit.rule(cx + 54, top + 88, 40, 104, skin);
        kit.rule(cx - 38, top + 194, 32, 176, blueDark);
        kit.rule(cx + 6, top + 194, 32, 176, blueDark);
        kit.rule(cx - 42, top + 370, 38, 16, 0xFF202528);
        kit.rule(cx + 4, top + 370, 38, 16, 0xFF202528);
        // The rifle crosses the operator's chest, like the reference pose.
        kit.rule(cx - 70, top + 126, 170, 14, 0xFF1B2023);
        kit.rule(cx + 76, top + 122, 52, 8, 0xFF1B2023);
        kit.rule(cx - 38, top + 140, 22, 52, 0xFF14191B);
        kit.rule(cx + 40, top + 138, 22, 34, 0xFF14191B);
    }

    private static List<TacticalUiKit.Rect> videoRowRects(int count) {
        List<TacticalUiKit.Rect> rects = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            rects.add(new TacticalUiKit.Rect(VIDEO_ROW_X, VIDEO_ROW_Y + index * VIDEO_ROW_STEP,
                    VIDEO_ROW_WIDTH, VIDEO_ROW_HEIGHT));
        }
        return rects;
    }

    private void drawHeader(TacticalUiKit kit, LoadoutView view) {
        MatchStateS2CPacket match = ClientGameState.match();
        String team = match == null ? "SPECTATOR" : match.team();
        kit.logo(50, 26, 40);
        kit.text("B4C", 100, 30, TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
        kit.text("TAXTIXLEMC", 100, 50, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);
        String objective = switch (team) {
            case "ALPHA" -> "Rescue the hostage (J to pick up).";
            case "BRAVO" -> "Stop the extraction.";
            default -> "Spectating.";
        };
        int accent = switch (team) {
            case "ALPHA" -> TacticalUiKit.ATTACKERS;
            case "BRAVO" -> TacticalUiKit.DEFENDERS;
            default -> TacticalUiKit.TEXT_DIM;
        };
        kit.chip(new TacticalUiKit.Rect(CHIP_X, CHIP_Y, CHIP_WIDTH, CHIP_HEIGHT),
                switch (team) {
                    case "ALPHA" -> "ATTACK";
                    case "BRAVO" -> "DEFEND";
                    default -> "SPECTATE";
                }, accent);
        kit.text(objective, CHIP_X, 130, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);

        kit.text("LOADOUT", TITLE_X, TITLE_Y, TacticalUiKit.FONT_DISPLAY, TacticalUiKit.TEXT);
        kit.rule(TITLE_X, TITLE_Y + 42, 250, 2, TacticalUiKit.ACCENT);
        kit.textRight(view.timerText(), 1232, TITLE_Y, TacticalUiKit.FONT_NUMBER,
                view.timerLow() ? TacticalUiKit.DANGER : TacticalUiKit.TEXT);
        String round = match == null
                ? "WAITING FOR MATCH"
                : "ROUND " + match.round() + "  //  " + (match.mapId().isBlank() ? "—" : match.mapId().toUpperCase());
        kit.textRight(round, 1232, 88, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);
    }

    private void drawClassRows(TacticalUiKit kit, LoadoutView view, List<TacticalUiKit.Rect> rows,
                               TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        LoadoutOptionsS2CPacket options = ClientGameState.loadoutOptions();
        for (int index = 0; index < rows.size(); index++) {
            TacticalUiKit.Rect rect = rows.get(index);
            LoadoutView.Row row = view.rows().get(index);
            boolean hovered = rect.contains(canvas, mouseX, mouseY);
            boolean selected = row.selected();
            int fill = selected ? TacticalUiKit.ACCENT_WASH
                    : hovered ? 0xFF1B242E : 0x24101419;
            int border = selected ? TacticalUiKit.ACCENT
                    : hovered ? TacticalUiKit.mix(TacticalUiKit.BORDER, TacticalUiKit.ACCENT, 0.5F)
                    : TacticalUiKit.BORDER;
            kit.panel(rect, fill, border, selected ? TacticalUiKit.ACCENT : 0);
            if (selected || hovered) {
                kit.cornerTicks(rect, 11, selected ? TacticalUiKit.ACCENT : TacticalUiKit.TEXT_MUTED);
            }

            kit.text(Integer.toString(index + 1), rect.x() + 16, rect.y() + 16,
                    TacticalUiKit.FONT_SECTION, selected ? TacticalUiKit.ACCENT : TacticalUiKit.TEXT_DIM);
            kit.text(row.label().toUpperCase(), rect.x() + 44, rect.y() + 12,
                    TacticalUiKit.FONT_TITLE, selected ? TacticalUiKit.TEXT : TacticalUiKit.TEXT);

            LoadoutOptionsS2CPacket.ClassOption option = option(options, row.classId());
            String summary = option == null
                    ? "NO WEAPONS CONFIGURED"
                    : names(option.primaries()) + "  ·  " + names(option.secondaries());
            kit.text(summary, rect.x() + 44, rect.y() + 52, TacticalUiKit.FONT_BODY,
                    selected ? TacticalUiKit.TEXT_MUTED : TacticalUiKit.TEXT_DIM);

            String gadgets = option == null ? "" : names(option.gadgets());
            if (!gadgets.isEmpty()) {
                kit.text(gadgets, rect.x() + 44, rect.y() + 70, TacticalUiKit.FONT_BODY,
                        TacticalUiKit.TEXT_DIM);
            }
        }
        if (rows.isEmpty()) {
            kit.panel(new TacticalUiKit.Rect(ROW_X, ROW_Y, ROW_WIDTH, ROW_HEIGHT));
            kit.textCentered("WAITING FOR THE SERVER'S CLASSES…", ROW_X + ROW_WIDTH / 2.0F,
                    ROW_Y + 38, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
        }
    }

    private void drawWeaponPanels(TacticalUiKit kit, LoadoutView view) {
        LoadoutOptionsS2CPacket options = ClientGameState.loadoutOptions();
        LoadoutOptionsS2CPacket.ClassOption option = option(options, view.selectedId());
        drawWeaponPanel(kit, new TacticalUiKit.Rect(PANEL_X, PRIMARY_Y, PANEL_WIDTH, PRIMARY_HEIGHT),
                "PRIMARY", option == null ? List.of() : option.primaries(), "SLOT 1");
        drawWeaponPanel(kit, new TacticalUiKit.Rect(PANEL_X, SECONDARY_Y, PANEL_WIDTH, SECONDARY_HEIGHT),
                "SECONDARY", option == null ? List.of() : option.secondaries(), "SLOT 2");
        drawWeaponPanel(kit, new TacticalUiKit.Rect(PANEL_X, GADGET_Y, PANEL_WIDTH, GADGET_HEIGHT),
                "GADGETS", option == null ? List.of() : option.gadgets(), "SLOTS 3–4");
    }

    private void drawWeaponPanel(TacticalUiKit kit, TacticalUiKit.Rect rect, String title,
                                 List<String> ids, String slot) {
        kit.panel(rect);
        kit.cornerTicks(rect, 12, 0x80FFFFFF);
        kit.text(title, rect.x() + 16, rect.y() + 14, TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
        kit.textRight(slot, rect.right() - 16, rect.y() + 16, TacticalUiKit.FONT_BODY,
                TacticalUiKit.TEXT_DIM);
        kit.divider(rect.x() + 16, rect.y() + 34, rect.width() - 32);
        if (ids.isEmpty()) {
            kit.text("NOT CONFIGURED", rect.x() + 16, rect.y() + 46, TacticalUiKit.FONT_BODY,
                    TacticalUiKit.TEXT_DIM);
            return;
        }
        float y = rect.y() + 44;
        for (String id : ids) {
            if (y + 12 > rect.bottom() - 8) {
                break;
            }
            if (drawItemModel(kit, id, rect.x() + 27, y - 4, 1.25F)) {
                kit.text(itemName(id), rect.x() + 46, y, TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
            } else {
                kit.text(itemName(id), rect.x() + 16, y, TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
            }
            kit.textRight(id, rect.right() - 16, y + 4, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            y += 26;
        }
    }

    private void drawOperatorCard(TacticalUiKit kit, LoadoutView view, int mouseX, int mouseY) {
        kit.panel(new TacticalUiKit.Rect(CARD_X, CARD_Y, CARD_WIDTH, CARD_HEIGHT));
        kit.text("OPERATOR", CARD_X + 32, CARD_Y + 22, TacticalUiKit.FONT_SECTION,
                TacticalUiKit.TEXT_MUTED);
        kit.textRight(view.ready() ? "STANDBY" : "SELECTING",
                CARD_X + CARD_WIDTH - 32, CARD_Y + 24, TacticalUiKit.FONT_BODY,
                view.ready() ? TacticalUiKit.SUCCESS : TacticalUiKit.TEXT_DIM);
        kit.divider(CARD_X + 32, CARD_Y + 40, CARD_WIDTH - 64);

        // The player's own character stands above the name plate, as on the video
        // screen; the flat figure below it is only the before-a-player fallback.
        float centerX = CARD_X + CARD_WIDTH / 2.0F;
        if (!drawPlayerModel(kit, centerX, CARD_Y + 300.0F, 110, mouseX, mouseY)) {
            drawOperator(kit, centerX, CARD_Y + 56);
        }

        String name = this.client != null && this.client.player != null
                ? this.client.player.getGameProfile().getName()
                : "—";
        MatchStateS2CPacket match = ClientGameState.match();
        String team = match == null ? "SPECTATOR" : match.team();
        int teamColor = switch (team) {
            case "ALPHA" -> TacticalUiKit.ATTACKERS;
            case "BRAVO" -> TacticalUiKit.DEFENDERS;
            default -> TacticalUiKit.TEXT_DIM;
        };
        String side = switch (team) {
            case "ALPHA" -> "ATTACKERS";
            case "BRAVO" -> "DEFENDERS";
            default -> "SPECTATOR";
        };

        kit.cornerTicks(new TacticalUiKit.Rect(CARD_X, CARD_Y, CARD_WIDTH, CARD_HEIGHT), 16, 0x803EA6FF);
        kit.text(name, CARD_X + 32, CARD_Y + 318, TacticalUiKit.FONT_TITLE, TacticalUiKit.TEXT);
        kit.textRight(side, CARD_X + CARD_WIDTH - 32, CARD_Y + 320,
                TacticalUiKit.FONT_SECTION, teamColor);
        kit.text(view.selectedLabel().isBlank() ? "NO CLASS SELECTED" : view.selectedLabel().toUpperCase(),
                CARD_X + 32, CARD_Y + 346, TacticalUiKit.FONT_SECTION,
                view.selected() ? TacticalUiKit.TEXT_MUTED : TacticalUiKit.TEXT_DIM);
        kit.text(view.readyText(), CARD_X + 32, CARD_Y + 376, TacticalUiKit.FONT_BODY,
                TacticalUiKit.TEXT_MUTED);
        kit.bar(new TacticalUiKit.Rect(CARD_X + 32, CARD_Y + 400, CARD_WIDTH - 64, 8),
                view.totalPlayers() <= 0 ? 0.0F : view.readyCount() / (float) view.totalPlayers());
        kit.text(view.ready() ? "READY FOR THE ROUND" : "PICK A CLASS OR READY UP",
                CARD_X + 32, CARD_Y + 418, TacticalUiKit.FONT_BODY,
                view.ready() ? TacticalUiKit.SUCCESS : TacticalUiKit.TEXT_DIM);
    }

    /** A flat operator silhouette built from kit primitives: helmet, torso, limbs, rifle. */
    private void drawOperator(TacticalUiKit kit, float centerX, float top) {
        int plate = 0xFF243140;
        int skin = 0xFF3A4A5C;
        int accent = 0xFF37A6FF;
        kit.rule(centerX - 22, top, 44, 40, skin);
        kit.rule(centerX - 26, top - 6, 52, 12, plate);
        kit.rule(centerX - 18, top + 16, 36, 8, accent);
        kit.rule(centerX - 30, top + 42, 60, 92, plate);
        kit.rule(centerX - 12, top + 50, 24, 76, 0xFF1B2530);
        kit.rule(centerX - 46, top + 50, 16, 74, skin);
        kit.rule(centerX + 30, top + 50, 16, 74, skin);
        kit.rule(centerX - 26, top + 134, 22, 84, plate);
        kit.rule(centerX + 4, top + 134, 22, 84, plate);
        kit.rule(centerX - 30, top + 214, 28, 10, 0xFF121821);
        kit.rule(centerX + 2, top + 214, 28, 10, 0xFF121821);
        kit.rule(centerX + 18, top + 78, 84, 10, 0xFF1B2530);
        kit.rule(centerX + 66, top + 70, 40, 6, accent);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(this.width, this.height);
        LoadoutView view = view();
        boolean video = ClientUiSettings.video();
        List<TacticalUiKit.Rect> rows = video
                ? videoRowRects(view.rows().size())
                : rowRects(view.rows().size());
        for (int index = 0; index < rows.size(); index++) {
            if (rows.get(index).contains(canvas, mouseX, mouseY)) {
                select(view.rows().get(index).classId());
                return true;
            }
        }
        if ((video ? VIDEO_READY : READY_BUTTON).contains(canvas, mouseX, mouseY)) {
            toggleReady(view);
            return true;
        }
        if (video && !view.selectedId().isBlank()) {
            LoadoutOptionsS2CPacket.ClassOption option =
                    option(ClientGameState.loadoutOptions(), view.selectedId());
            if (option != null
                    && (chooseWeaponRow(canvas, mouseX, mouseY, VIDEO_PRIMARY,
                            option.primaries(), view.selectedId(), true)
                    || chooseWeaponRow(canvas, mouseX, mouseY, VIDEO_SECONDARY,
                            option.secondaries(), view.selectedId(), false))) {
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /**
     * Maps a click inside one weapon panel to the id on that row. Returns false
     * when the click missed every row of the slot, so the next slot can try.
     */
    private boolean chooseWeaponRow(TacticalUiKit.Canvas canvas, double mouseX, double mouseY,
                                    TacticalUiKit.Rect panel, List<String> ids, String classId,
                                    boolean primary) {
        List<TacticalUiKit.Rect> rows = weaponRowRects(panel, ids.size());
        for (int index = 0; index < rows.size(); index++) {
            if (rows.get(index).contains(canvas, mouseX, mouseY)) {
                chooseWeapon(classId, ids.get(index), primary);
                return true;
            }
        }
        return false;
    }

    /** Sends the class with one slot replaced; the other slots keep their picks. */
    private void chooseWeapon(String classId, String id, boolean primary) {
        LoadoutOptionsS2CPacket.ClassOption option =
                option(ClientGameState.loadoutOptions(), classId);
        if (option == null || id == null || id.isBlank()) {
            return;
        }
        String primaryId = primary ? id : chosenPrimary(option);
        String secondaryId = primary ? chosenSecondary(option) : id;
        ClientPacketHandler.send(new SelectLoadoutC2SPacket(
                classId, primaryId, secondaryId, chosenGadget(option)));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        LoadoutView view = view();
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_5) {
            selectIndex(view, keyCode - GLFW.GLFW_KEY_1);
            return true;
        }
        switch (keyCode) {
            case GLFW.GLFW_KEY_R -> {
                toggleReady(view);
                return true;
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                toggleReady(view);
                return true;
            }
            case GLFW.GLFW_KEY_UP -> {
                selectIndex(view, view.stepping(-1).selectedIndex());
                return true;
            }
            case GLFW.GLFW_KEY_DOWN -> {
                selectIndex(view, view.stepping(1).selectedIndex());
                return true;
            }
            default -> {
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(null);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private LoadoutView view() {
        MatchStateS2CPacket match = ClientGameState.match();
        LoadoutOptionsS2CPacket options = ClientGameState.loadoutOptions();
        LoadoutStateS2CPacket state = ClientGameState.loadoutState();
        List<String> classIds = new ArrayList<>();
        if (options != null) {
            for (LoadoutOptionsS2CPacket.ClassOption option : options.classes()) {
                classIds.add(option.classId());
            }
        }
        LoadoutStateS2CPacket.Entry mine = myEntry(state);
        int readyCount = 0;
        int total = 0;
        if (state != null) {
            for (LoadoutStateS2CPacket.Entry entry : state.entries()) {
                total++;
                if (entry.ready()) {
                    readyCount++;
                }
            }
        }
        return LoadoutView.of(classIds,
                mine == null ? "" : mine.classId(),
                mine != null && mine.ready(),
                readyCount,
                total,
                match == null ? 0 : match.timerSeconds());
    }

    private LoadoutStateS2CPacket.Entry myEntry(LoadoutStateS2CPacket state) {
        if (state == null || this.client == null || this.client.player == null) {
            return null;
        }
        UUID mine = this.client.player.getUuid();
        for (LoadoutStateS2CPacket.Entry entry : state.entries()) {
            if (mine.equals(entry.playerId())) {
                return entry;
            }
        }
        return null;
    }

    private void selectIndex(LoadoutView view, int index) {
        List<String> ids = view.classIds();
        if (index >= 0 && index < ids.size()) {
            select(ids.get(index));
        }
    }

    /**
     * Sends a class. The player's gun picks ride along when the new class offers
     * them, so switching class never throws a choice away; a slot the class does
     * not offer falls back to that class's own default, exactly what the server
     * validates.
     */
    private void select(String classId) {
        LoadoutOptionsS2CPacket options = ClientGameState.loadoutOptions();
        LoadoutOptionsS2CPacket.ClassOption option = option(options, classId);
        if (option == null) {
            return;
        }
        ClientPacketHandler.send(new SelectLoadoutC2SPacket(
                classId,
                chosenPrimary(option),
                chosenSecondary(option),
                chosenGadget(option)));
    }

    /** The id the server says the primary slot holds, or the class default before one arrives. */
    private String chosenPrimary(LoadoutOptionsS2CPacket.ClassOption option) {
        return chosenSlot(option, true);
    }

    /** The id the server says the secondary slot holds, or the class default. */
    private String chosenSecondary(LoadoutOptionsS2CPacket.ClassOption option) {
        return chosenSlot(option, false);
    }

    /**
     * The server's pick for one slot, but only while the class still offers it:
     * a stale id from the previous class must not be sent back.
     */
    private String chosenSlot(LoadoutOptionsS2CPacket.ClassOption option, boolean primary) {
        if (option == null) {
            return "";
        }
        List<String> ids = primary ? option.primaries() : option.secondaries();
        LoadoutStateS2CPacket.Entry mine = myEntry(ClientGameState.loadoutState());
        String chosen = mine == null ? "" : (primary ? mine.primaryId() : mine.secondaryId());
        if (chosen != null && !chosen.isBlank() && ids.contains(chosen)) {
            return chosen;
        }
        return first(ids);
    }

    /** The server's gadget for this player, or the class's first gadget. */
    private String chosenGadget(LoadoutOptionsS2CPacket.ClassOption option) {
        LoadoutStateS2CPacket.Entry mine = myEntry(ClientGameState.loadoutState());
        String chosen = mine == null ? "" : mine.gadgetId();
        if (chosen != null && !chosen.isBlank()) {
            return chosen;
        }
        return option == null ? "" : first(option.gadgets());
    }

    private void toggleReady(LoadoutView view) {
        ClientPacketHandler.send(new ReadyC2SPacket(!view.ready()));
    }

    private static List<TacticalUiKit.Rect> rowRects(int count) {
        List<TacticalUiKit.Rect> rects = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            rects.add(new TacticalUiKit.Rect(ROW_X, ROW_Y + index * ROW_STEP, ROW_WIDTH, ROW_HEIGHT));
        }
        return rects;
    }

    private static LoadoutOptionsS2CPacket.ClassOption option(LoadoutOptionsS2CPacket options, String classId) {
        if (options == null || classId == null || classId.isBlank()) {
            return null;
        }
        for (LoadoutOptionsS2CPacket.ClassOption option : options.classes()) {
            if (option.classId().equalsIgnoreCase(classId)) {
                return option;
            }
        }
        return null;
    }

    private static String first(List<String> ids) {
        return ids == null || ids.isEmpty() ? "" : ids.get(0);
    }

    private static String names(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return "—";
        }
        List<String> names = new ArrayList<>(ids.size());
        for (String id : ids) {
            names.add(itemName(id));
        }
        return String.join(" + ", names);
    }

    /** The item's display name, or the raw id when the mod's item is not installed. */
    private static String itemName(String id) {
        if (id == null || id.isBlank()) {
            return "—";
        }
        Identifier identifier = Identifier.tryParse(id);
        if (identifier == null || !Registries.ITEM.containsId(identifier)) {
            return id;
        }
        Item item = Registries.ITEM.get(identifier);
        String name = item.getName().getString();
        return name == null || name.isBlank() ? id : name;
    }

    private static TacticalUiKit.ButtonState buttonState(
            TacticalUiKit.Rect rect, TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        return rect.contains(canvas, mouseX, mouseY)
                ? TacticalUiKit.ButtonState.HOVERED
                : TacticalUiKit.ButtonState.NORMAL;
    }
}
