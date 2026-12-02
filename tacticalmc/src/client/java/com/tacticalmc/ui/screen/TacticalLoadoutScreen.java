package com.tacticalmc.ui.screen;

import com.tacticalmc.network.ClientPacketHandler;
import com.tacticalmc.network.packet.c2s.ReadyC2SPacket;
import com.tacticalmc.network.packet.c2s.SelectLoadoutC2SPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutStateS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.ui.TacticalUiKit;
import com.tacticalmc.client.ClientGameState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.Item;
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
 * shown as its raw id rather than disappearing. A class click (or keys 1–5)
 * sends {@link SelectLoadoutC2SPacket} with the class and its own configured
 * weapon ids, exactly what the server validates; the READY button toggles
 * {@link ReadyC2SPacket}. The server's {@code LoadoutStateS2CPacket} is what
 * highlights the class and fills the ready count, so the screen never claims a
 * choice the server refused.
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

    public TacticalLoadoutScreen() {
        super(Text.literal("Loadout"));
    }

    @Override
    protected void init() {
        // No widgets: every element is drawn by TacticalUiKit.
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        LoadoutView view = view();
        List<TacticalUiKit.Rect> rows = rowRects(view.rows().size());
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            TacticalUiKit.Canvas canvas = kit.canvas();
            kit.dim(TacticalUiKit.BACKDROP);
            kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, 4, TacticalUiKit.ACCENT);

            drawHeader(kit, view);
            drawClassRows(kit, view, rows, canvas, mouseX, mouseY);
            drawWeaponPanels(kit, view);
            drawOperatorCard(kit, view);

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

    private void drawHeader(TacticalUiKit kit, LoadoutView view) {
        MatchStateS2CPacket match = ClientGameState.match();
        String team = match == null ? "SPECTATOR" : match.team();
        kit.logo(50, 26, 40);
        kit.text("B4C", 100, 30, TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
        kit.text("TAXTIXLEMC", 100, 50, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);
        String objective = switch (team) {
            case "ALPHA" -> "Rescue the hostage.";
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
            kit.text(itemName(id), rect.x() + 16, y, TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
            kit.textRight(id, rect.right() - 16, y + 4, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            y += 26;
        }
    }

    private void drawOperatorCard(TacticalUiKit kit, LoadoutView view) {
        kit.panel(new TacticalUiKit.Rect(CARD_X, CARD_Y, CARD_WIDTH, CARD_HEIGHT));
        kit.text("OPERATOR", CARD_X + 32, CARD_Y + 22, TacticalUiKit.FONT_SECTION,
                TacticalUiKit.TEXT_MUTED);
        kit.textRight(view.ready() ? "STANDBY" : "SELECTING",
                CARD_X + CARD_WIDTH - 32, CARD_Y + 24, TacticalUiKit.FONT_BODY,
                view.ready() ? TacticalUiKit.SUCCESS : TacticalUiKit.TEXT_DIM);
        kit.divider(CARD_X + 32, CARD_Y + 40, CARD_WIDTH - 64);

        drawOperator(kit, CARD_X + CARD_WIDTH / 2.0F, CARD_Y + 56);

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
        List<TacticalUiKit.Rect> rows = rowRects(view.rows().size());
        for (int index = 0; index < rows.size(); index++) {
            if (rows.get(index).contains(canvas, mouseX, mouseY)) {
                select(view.rows().get(index).classId());
                return true;
            }
        }
        if (READY_BUTTON.contains(canvas, mouseX, mouseY)) {
            toggleReady(view);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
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

    /** Sends the class and its own configured slot ids, exactly what the server validates. */
    private void select(String classId) {
        LoadoutOptionsS2CPacket options = ClientGameState.loadoutOptions();
        LoadoutOptionsS2CPacket.ClassOption option = option(options, classId);
        if (option == null) {
            return;
        }
        ClientPacketHandler.send(new SelectLoadoutC2SPacket(
                classId,
                first(option.primaries()),
                first(option.secondaries()),
                first(option.gadgets())));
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
