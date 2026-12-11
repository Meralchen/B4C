package com.tacticalmc.ui.screen;

import com.tacticalmc.arena.MapCatalog;
import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.client.hud.HudFaces;
import com.tacticalmc.config.ModConfigs;
import com.tacticalmc.matchmaking.ClientMatchCache;
import com.tacticalmc.matchmaking.ClientMatchmaking;
import com.tacticalmc.matchmaking.ClientReadyMaps;
import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * The multiplayer lobby, rebuilt from the reference footage's own frame (0:00):
 * an oversized MULTIPLAYER wordmark top-left, a row of tabs, a column of five
 * grey stone buttons on the left and one status panel plus one map card on the
 * right. The player card with the queue bar sits top-right, and the two small
 * buttons under the stack are the footage's Back/Options pair.
 *
 * <p>Everything on the screen is live: the stack's first button is the real
 * queue, the third cycles the real deployment map, the tabs show the real ready
 * maps, endpoint and controls, and the map card shows art from the world that
 * would actually be dealt. No playlist is printed that the server cannot run.
 */
@Environment(EnvType.CLIENT)
public final class TacticalLobbyScreen extends Screen {
    private static final String[] STACK = {
            "Quick Match", "Hostage Rescue", "Deployment Map", "Loadout", "Options"
    };
    private static final int TAB_PLAY = 0;
    private static final int TAB_WEAPONS = 1;
    private static final int TAB_CAREER = 2;
    private static final int TAB_STORE = 3;
    /** Sub-view under PLAY: the old MAPS, SERVER and HELP panels. */
    private static final int PLAY_MAIN = 0;
    private static final int PLAY_MAPS = 1;
    private static final int PLAY_SERVER = 2;
    private static final int PLAY_HELP = 3;
    private static final String[] LINKS = {"MAPS", "SERVER", "HELP"};

    private final Screen parent;
    private String selectedMap = ClientReadyMaps.RANDOM.id();
    private String hint = "PICK A MAP OR QUEUE";
    private int tab = TAB_PLAY;
    private int playPanel = PLAY_MAIN;
    private int ticks;

    public TacticalLobbyScreen(Screen parent) {
        super(Text.literal("Multiplayer"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        // No widgets: every element is drawn by TacticalUiKit.
        ClientReadyMaps.refresh();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0xFF05080A);
        LobbyStatus.View view = view();
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            TacticalUiKit.Canvas canvas = kit.canvas();
            LobbyChrome.background(kit);
            LobbyChrome.title(kit);
            drawPlayerCard(kit, view);

            for (int index = 0; index < LobbyChrome.TABS.length; index++) {
                LobbyChrome.tab(kit, LobbyChrome.TABS[index], LobbyChrome.TAB_LABELS[index],
                        this.tab == index);
            }
            drawStack(kit, view, canvas, mouseX, mouseY);
            if (this.tab == TAB_PLAY) {
                drawLinks(kit, canvas, mouseX, mouseY);
            }
            drawSidePanel(kit, view, canvas, mouseX, mouseY);
            drawMapCard(kit, canvas, mouseX, mouseY);

            LobbyChrome.footerButton(kit, LobbyChrome.BACK, "Back",
                    LobbyChrome.BACK.contains(canvas, mouseX, mouseY));
            LobbyChrome.footerButton(kit, LobbyChrome.OPTIONS, "Options",
                    LobbyChrome.OPTIONS.contains(canvas, mouseX, mouseY));
            kit.text(shortName(this.hint, 620, kit, TacticalUiKit.FONT_VIDEO_BODY),
                    320, 670, TacticalUiKit.FONT_VIDEO_BODY, 0xFFB9E4E2);
            LobbyChrome.version(kit, LobbyChrome.versionLine());
        }
    }

    // ------------------------------------------------------------------ top

    /**
     * The footage's player card: a level number, the player's head, their name
     * and a progress bar. The bar is the live queue fill, so it means something
     * before a match instead of showing a fake level.
     */
    private void drawPlayerCard(TacticalUiKit kit, LobbyStatus.View view) {
        String name = this.client != null && this.client.player != null
                ? this.client.player.getGameProfile().getName()
                : this.client != null && this.client.getSession() != null
                ? this.client.getSession().getUsername() : "PROFILE";
        kit.textRight("1", 1088, 20, TacticalUiKit.FONT_VIDEO_TITLE, 0xFFD8E0DC);
        if (this.client != null && this.client.player != null) {
            HudFaces.drawFace(kit, this.client, this.client.player.getUuid(), 1100, 16, 26);
        } else {
            kit.rule(1100, 16, 26, 26, 0xFF3B4448);
        }
        kit.text(name, 1136, 20, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT);
        kit.text(view.queued() ? "IN QUEUE" : "ONLINE", 1136, 36,
                TacticalUiKit.FONT_VIDEO_BODY,
                view.queued() ? TacticalUiKit.SUCCESS : TacticalUiKit.TEXT_DIM);
        float fill = view.totalSeats() <= 0 ? 0.0F
                : Math.min(1.0F, view.filledSeats() / (float) view.totalSeats());
        TacticalUiKit.Rect bar = new TacticalUiKit.Rect(1100, 56, 128, 6);
        kit.rule(bar.x(), bar.y(), bar.width(), bar.height(), 0x99000000);
        kit.rule(bar.x(), bar.y(), Math.max(2.0F, bar.width() * fill), bar.height(),
                view.queued() ? TacticalUiKit.VIDEO_BLUE : 0xFF6F7B78);
        kit.textRight(view.filledSeats() + " / " + view.totalSeats(), 1228, 66,
                TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
    }

    // ---------------------------------------------------------------- stack

    private void drawStack(TacticalUiKit kit, LobbyStatus.View view, TacticalUiKit.Canvas canvas,
                           int mouseX, int mouseY) {
        TacticalUiKit.Rect[] rects = stackRects();
        String[] labels = STACK.clone();
        labels[0] = view.queued() ? "Leave Queue" : "Quick Match";

        for (int index = 0; index < rects.length; index++) {
            TacticalUiKit.Rect rect = rects[index];
            boolean hovered = rect.contains(canvas, mouseX, mouseY);
            if (index == 0) {
                // The footage gives Quick Match a map thumbnail on its right half.
                kit.stone(rect, labels[0], hovered ? TacticalUiKit.ButtonState.HOVERED
                        : view.primaryEnabled() ? TacticalUiKit.ButtonState.NORMAL
                        : TacticalUiKit.ButtonState.DISABLED);
                kit.image(TacticalUiKit.asset(cardTexture()),
                        new TacticalUiKit.Rect(rect.right() - 118, rect.y() + 3, 114, rect.height() - 6));
                kit.rule(rect.right() - 118, rect.y() + 3, 1, rect.height() - 6, 0xCC161616);
            } else if (index == 1) {
                kit.stoneSelected(rect, labels[1]);
            } else {
                kit.stone(rect, labels[index], hovered
                        ? TacticalUiKit.ButtonState.HOVERED : TacticalUiKit.ButtonState.NORMAL);
            }
            if (index == 2) {
                kit.textRight(shortName(cardTitle(), 120, kit, TacticalUiKit.FONT_VIDEO_BODY),
                        rect.right() - 12, rect.centerY() - kit.textHeight(TacticalUiKit.FONT_VIDEO_BODY) / 2.0F,
                        TacticalUiKit.FONT_VIDEO_BODY, 0xFFE6EBE8);
            }
        }
    }

    private static TacticalUiKit.Rect[] stackRects() {
        return new TacticalUiKit.Rect[]{LobbyChrome.STACK_ONE, LobbyChrome.STACK_TWO,
                LobbyChrome.STACK_THREE, LobbyChrome.STACK_FOUR, LobbyChrome.STACK_FIVE};
    }

    // ------------------------------------------------------------ side panel

    private void drawSidePanel(TacticalUiKit kit, LobbyStatus.View view, TacticalUiKit.Canvas canvas,
                               int mouseX, int mouseY) {
        TacticalUiKit.Rect panel = LobbyChrome.SIDE_PANEL;
        LobbyChrome.panelShadow(kit, panel);
        kit.panel(panel, 0xC8141718, 0xFF8A8A8A, 0);
        switch (this.tab) {
            case TAB_WEAPONS -> drawWeaponsPanel(kit);
            case TAB_CAREER -> drawCareerPanel(kit, view);
            case TAB_STORE -> drawStorePanel(kit);
            default -> {
                switch (this.playPanel) {
                    case PLAY_MAPS -> drawMapList(kit, canvas, mouseX, mouseY);
                    case PLAY_SERVER -> drawServerPanel(kit);
                    case PLAY_HELP -> drawHelpPanel(kit);
                    default -> drawQueuePanel(kit, view);
                }
            }
        }
    }

    /** The old MAPS, SERVER and HELP panels, kept under PLAY as small links. */
    private void drawLinks(TacticalUiKit kit, TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        for (int index = 0; index < LINKS.length; index++) {
            TacticalUiKit.Rect link = linkRect(index);
            boolean active = this.playPanel == index + 1;
            boolean hovered = link.contains(canvas, mouseX, mouseY);
            int colour = active ? TacticalUiKit.VIDEO_BLUE
                    : hovered ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_DIM;
            kit.text(LINKS[index], link.x(), link.y(), TacticalUiKit.FONT_VIDEO_BODY, colour);
            if (active) {
                kit.rule(link.x(), link.y() + 16,
                        kit.textWidth(LINKS[index], TacticalUiKit.FONT_VIDEO_BODY), 1,
                        TacticalUiKit.VIDEO_BLUE);
            }
        }
    }

    private static TacticalUiKit.Rect linkRect(int index) {
        return new TacticalUiKit.Rect(56 + index * 96, 516, 88, 22);
    }

    private void drawWeaponsPanel(TacticalUiKit kit) {
        TacticalUiKit.Rect panel = LobbyChrome.SIDE_PANEL;
        panelHeader(kit, "Weapons", "LOADOUT");
        String[] classes = {"ASSAULT", "RECON", "ASSASSIN", "SNIPER", "HEAVY"};
        int y = (int) panel.y() + 52;
        for (String name : classes) {
            kit.text(name, panel.x() + 16, y, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT);
            kit.textRight("PRIMARY  /  SECONDARY  /  GADGET", panel.right() - 16, y,
                    TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
            y += 26;
            kit.rule(panel.x() + 16, y - 8, panel.width() - 32, 1, 0x24FFFFFF);
        }
        kit.text("The loadout opens in a match (key L).", panel.x() + 16, panel.bottom() - 30,
                TacticalUiKit.FONT_VIDEO_BODY, 0xFF9AA4A1);
    }

    private void drawCareerPanel(TacticalUiKit kit, LobbyStatus.View view) {
        TacticalUiKit.Rect panel = LobbyChrome.SIDE_PANEL;
        panelHeader(kit, "Career", "LOCAL");
        String name = this.client != null && this.client.player != null
                ? this.client.player.getGameProfile().getName()
                : this.client != null && this.client.getSession() != null
                ? this.client.getSession().getUsername() : "PROFILE";
        kit.text(name, panel.x() + 16, panel.y() + 52, TacticalUiKit.FONT_VIDEO_BODY,
                TacticalUiKit.TEXT);
        kit.textRight(view.queued() ? "IN QUEUE" : "IDLE", panel.right() - 16, panel.y() + 52,
                TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
        kit.rule(panel.x() + 16, panel.y() + 70, panel.width() - 32, 1, 0x24FFFFFF);
        java.util.List<com.tacticalmc.match.CareerLog.Entry> history = ClientGameState.career();
        if (history.isEmpty()) {
            kit.text("No finished rounds yet.", panel.x() + 16, panel.y() + 82,
                    TacticalUiKit.FONT_VIDEO_BODY, 0xFF9AA4A1);
            return;
        }
        int y = (int) panel.y() + 80;
        for (com.tacticalmc.match.CareerLog.Entry entry : history) {
            String date = entry.date().length() >= 10 ? entry.date().substring(5) : entry.date();
            kit.text(date, panel.x() + 16, y, TacticalUiKit.FONT_VIDEO_BODY,
                    TacticalUiKit.TEXT_DIM);
            kit.text(shortName(entry.map(), 110, kit, TacticalUiKit.FONT_VIDEO_BODY),
                    panel.x() + 66, y, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT);
            kit.text(entry.result(), panel.x() + 190, y, TacticalUiKit.FONT_VIDEO_BODY,
                    "W".equals(entry.result()) ? TacticalUiKit.SUCCESS : TacticalUiKit.DANGER);
            kit.textRight(entry.kills() + " / " + entry.deaths(), panel.right() - 16, y,
                    TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT);
            y += 22;
        }
    }

    private void drawStorePanel(TacticalUiKit kit) {
        TacticalUiKit.Rect panel = LobbyChrome.SIDE_PANEL;
        panelHeader(kit, "Store", "COSMETICS");
        kit.text("No cosmetics in this build.", panel.x() + 16, panel.y() + 56,
                TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT);
        kit.text("Map art is chosen under PLAY > MAPS.", panel.x() + 16, panel.y() + 80,
                TacticalUiKit.FONT_VIDEO_BODY, 0xFF9AA4A1);
    }

    private void drawQueuePanel(TacticalUiKit kit, LobbyStatus.View view) {
        TacticalUiKit.Rect panel = LobbyChrome.SIDE_PANEL;
        panelHeader(kit, "Queue", view.queued() ? "LIVE" : "IDLE");
        String[][] rows = {
                {"SQUADS", "6 V 6"},
                {"OBJECTIVE", "HOSTAGE RESCUE"},
                {"MAPS", "5 + RANDOM"},
                {"FORMAT", "FIRST TO 2"},
                {"RESPAWNS", "NEXT ROUND"}
        };
        int y = (int) panel.y() + 52;
        for (String[] row : rows) {
            kit.text(row[0], panel.x() + 16, y, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
            kit.textRight(row[1], panel.right() - 16, y, TacticalUiKit.FONT_VIDEO_BODY,
                    TacticalUiKit.TEXT);
            y += 26;
            kit.rule(panel.x() + 16, y - 8, panel.width() - 32, 1, 0x24FFFFFF);
        }
        y += 4;
        kit.text(shortName(view.status(), 300, kit, TacticalUiKit.FONT_VIDEO_BODY), panel.x() + 16, y,
                TacticalUiKit.FONT_VIDEO_BODY, toneColor(view.tone()));
        kit.text(view.queued() ? "WAITING FOR PLAYERS" : "PRESS QUICK MATCH", panel.x() + 16,
                panel.bottom() - 30, TacticalUiKit.FONT_VIDEO_BODY, 0xFF9AA4A1);
    }

    /** One row per ready map; a click picks it, a cyan bar marks the pick. */
    private void drawMapList(TacticalUiKit kit, TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        TacticalUiKit.Rect panel = LobbyChrome.SIDE_PANEL;
        panelHeader(kit, "Deployment Maps", ClientReadyMaps.fetched() ? "READY" : "CHECKING");
        List<MapCatalog.Entry> maps = ClientReadyMaps.entries();
        for (int index = 0; index < maps.size(); index++) {
            MapCatalog.Entry map = maps.get(index);
            TacticalUiKit.Rect row = mapRow(index);
            boolean selected = map.id().equals(this.selectedMap);
            boolean hovered = row.contains(canvas, mouseX, mouseY);
            if (selected) {
                kit.rule(row.x(), row.y(), row.width(), row.height(), 0x502FA8FF);
                kit.rule(row.x(), row.y(), 4, row.height(), TacticalUiKit.VIDEO_BLUE);
            } else if (hovered) {
                kit.rule(row.x(), row.y(), row.width(), row.height(), 0x22FFFFFF);
            }
            kit.text(shortName(map.name(), 220, kit, TacticalUiKit.FONT_VIDEO_BODY),
                    row.x() + 14, row.y() + 8, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT);
            kit.textRight(ClientReadyMaps.fetched() ? "READY" : "CHECKING", row.right() - 12,
                    row.y() + 8, TacticalUiKit.FONT_VIDEO_BODY,
                    ClientReadyMaps.fetched() ? TacticalUiKit.SUCCESS : TacticalUiKit.TEXT_DIM);
        }
    }

    private void drawServerPanel(TacticalUiKit kit) {
        TacticalUiKit.Rect panel = LobbyChrome.SIDE_PANEL;
        panelHeader(kit, "Server", "LOCAL LOBBY");
        String[][] rows = {
                {"ENDPOINT", endpoint()},
                {"LOBBY PORT", Integer.toString(ModConfigs.get().matchmakingPort)},
                {"ROTATION", mapCount() + " MAPS"},
                {"MIN PLAYERS", Integer.toString(ModConfigs.get().minPlayersToStart)},
                {"ADMIN", "127.0.0.1:" + ModConfigs.get().matchmakingPort + "/admin"}
        };
        int y = (int) panel.y() + 52;
        for (String[] row : rows) {
            kit.text(row[0], panel.x() + 16, y, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
            kit.textRight(shortName(row[1], 200, kit, TacticalUiKit.FONT_VIDEO_BODY),
                    panel.right() - 16, y, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT);
            y += 30;
        }
        kit.text("The admin console edits maps, bans and", panel.x() + 16, panel.bottom() - 40,
                TacticalUiKit.FONT_VIDEO_BODY, 0xFF9AA4A1);
        kit.text("server.properties on the host machine.", panel.x() + 16, panel.bottom() - 24,
                TacticalUiKit.FONT_VIDEO_BODY, 0xFF9AA4A1);
    }

    private void drawHelpPanel(TacticalUiKit kit) {
        TacticalUiKit.Rect panel = LobbyChrome.SIDE_PANEL;
        panelHeader(kit, "Controls", "IN MATCH");
        String[][] rows = {
                {"WASD  /  SPACE", "MOVE"},
                {"MOUSE", "AIM  /  FIRE"},
                {"J", "PICK UP THE HOSTAGE"},
                {"G", "LAUNCH THE DRONE"},
                {"L", "CHANGE THE LOADOUT"},
                {"TAB", "SCOREBOARD"},
                {"ESC", "GAME MENU"}
        };
        int y = (int) panel.y() + 50;
        for (String[] row : rows) {
            kit.text(row[0], panel.x() + 16, y, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.ACCENT);
            kit.textRight(row[1], panel.right() - 16, y, TacticalUiKit.FONT_VIDEO_BODY,
                    TacticalUiKit.TEXT);
            y += 28;
        }
    }

    private void panelHeader(TacticalUiKit kit, String title, String right) {
        TacticalUiKit.Rect panel = LobbyChrome.SIDE_PANEL;
        kit.text(title, panel.x() + 16, panel.y() + 14, TacticalUiKit.FONT_VIDEO_TITLE,
                TacticalUiKit.TEXT);
        kit.textRight(right, panel.right() - 16, panel.y() + 20, TacticalUiKit.FONT_VIDEO_BODY,
                TacticalUiKit.TEXT_DIM);
        kit.rule(panel.x() + 16, panel.y() + 40, panel.width() - 32, 1, 0x5FFFFFFF);
    }

    /** Geometry of one map row, shared by drawing and clicks. */
    private static TacticalUiKit.Rect mapRow(int index) {
        TacticalUiKit.Rect panel = LobbyChrome.SIDE_PANEL;
        return new TacticalUiKit.Rect(panel.x() + 10, panel.y() + 50 + index * 44,
                panel.width() - 20, 40);
    }

    // --------------------------------------------------------------- map card

    private void drawMapCard(TacticalUiKit kit, TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        TacticalUiKit.Rect card = LobbyChrome.MAP_CARD;
        boolean hovered = card.contains(canvas, mouseX, mouseY);
        LobbyChrome.panelShadow(kit, card);
        kit.panel(card, 0xC8141718, hovered ? 0xFFBBD9D2 : 0xFF8A8A8A, 0);
        kit.image(TacticalUiKit.asset(cardTexture()),
                new TacticalUiKit.Rect(card.x() + 1, card.y() + 1, card.width() - 2, card.height() - 2));
        kit.gradient(new TacticalUiKit.Rect(card.x(), card.y() + 78, card.width(), card.height() - 78),
                0x00000000, 0xE6040708);
        kit.text("NEXT MAP", card.x() + 14, card.y() + 100, TacticalUiKit.FONT_VIDEO_BODY,
                TacticalUiKit.TEXT_MUTED);
        kit.text(shortName(cardTitle(), 260, kit, TacticalUiKit.FONT_VIDEO_TITLE),
                card.x() + 14, card.y() + 116, TacticalUiKit.FONT_VIDEO_TITLE, TacticalUiKit.TEXT);
        int index = ClientReadyMaps.ids().indexOf(this.selectedMap);
        for (int dot = 0; dot < ClientReadyMaps.entries().size(); dot++) {
            kit.rule(card.right() - 20 - dot * 14, card.y() + 118, 8, 8,
                    dot == index ? TacticalUiKit.VIDEO_BLUE : 0x665F6C6D);
        }
        kit.textRight("CLICK TO CYCLE", card.right() - 14, card.bottom() - 18,
                TacticalUiKit.FONT_VIDEO_BODY, 0xFFE6EBE8);
    }

    // ----------------------------------------------------------------- labels

    private String cardTitle() {
        if ("gta-5-galaxy-super-yacht".equals(this.selectedMap)) {
            return "GALAXY SUPER YACHT";
        }
        return ClientReadyMaps.displayName(this.selectedMap);
    }

    private String cardTexture() {
        return switch (this.selectedMap) {
            case "house" -> "textures/ui/card_house.jpg";
            case "gta-5-galaxy-super-yacht" -> "textures/ui/card_yacht.jpg";
            case "frutiger-aero-mall-1-1" -> "textures/ui/card_mall.jpg";
            case "frutiger-aero-spawn" -> "textures/ui/card_spawn.jpg";
            default -> "textures/ui/card_random.jpg";
        };
    }

    private static String mapCount() {
        return Integer.toString(Math.max(0, ClientReadyMaps.entries().size() - 1));
    }

    private static String endpoint() {
        ModConfigs.Config config = ModConfigs.get();
        return config.matchmakingHost + ":" + config.matchmakingPort;
    }

    private static int toneColor(LobbyStatus.Tone tone) {
        return switch (tone) {
            case ALERT -> TacticalUiKit.DANGER;
            case SUCCESS -> TacticalUiKit.SUCCESS;
            case NEUTRAL -> TacticalUiKit.TEXT_MUTED;
        };
    }

    private static String shortName(String name, int maxWidth, TacticalUiKit kit, float font) {
        if (kit.textWidth(name, font) <= maxWidth) {
            return name;
        }
        String shortened = name;
        while (shortened.length() > 3 && kit.textWidth(shortened + "...", font) > maxWidth) {
            shortened = shortened.substring(0, shortened.length() - 1);
        }
        return shortened + "...";
    }

    private LobbyStatus.View view() {
        ClientMatchCache cache = ClientMatchmaking.get().cache();
        ModConfigs.Config config = ModConfigs.get();
        return LobbyStatus.of(
                cache.phase(),
                cache.queueState(),
                cache.queueCount(),
                cache.queueNeeded(),
                cache.queuePosition(),
                cache.message(),
                config.minPlayersToStart);
    }

    // --------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(this.width, this.height);
        LobbyStatus.View view = view();

        for (int index = 0; index < LobbyChrome.TABS.length; index++) {
            if (LobbyChrome.TABS[index].contains(canvas, mouseX, mouseY)) {
                this.tab = index;
                this.playPanel = PLAY_MAIN;
                return true;
            }
        }
        if (this.tab == TAB_PLAY) {
            for (int index = 0; index < LINKS.length; index++) {
                if (linkRect(index).contains(canvas, mouseX, mouseY)) {
                    this.playPanel = index + 1;
                    return true;
                }
            }
        }
        TacticalUiKit.Rect[] rects = stackRects();
        if (rects[0].contains(canvas, mouseX, mouseY)) {
            if (view.primaryEnabled() || view.queued()) {
                activate(view);
            } else {
                this.hint = view.status();
            }
            return true;
        }
        if (rects[1].contains(canvas, mouseX, mouseY)) {
            this.tab = TAB_PLAY;
            this.hint = "6 V 6  //  RESCUE OR DEFEND THE HOSTAGE";
            return true;
        }
        if (rects[2].contains(canvas, mouseX, mouseY)) {
            cycleMap(1);
            return true;
        }
        if (rects[3].contains(canvas, mouseX, mouseY)) {
            this.tab = TAB_WEAPONS;
            this.playPanel = PLAY_MAIN;
            this.hint = "THE LOADOUT OPENS IN A MATCH  //  KEY L";
            return true;
        }
        if (rects[4].contains(canvas, mouseX, mouseY)) {
            this.client.setScreen(new OptionsScreen(this, this.client.options));
            return true;
        }
        if (this.tab == TAB_PLAY && this.playPanel == PLAY_MAPS) {
            List<MapCatalog.Entry> maps = ClientReadyMaps.entries();
            for (int index = 0; index < maps.size(); index++) {
                if (mapRow(index).contains(canvas, mouseX, mouseY)) {
                    this.selectedMap = maps.get(index).id();
                    this.hint = ClientReadyMaps.displayName(this.selectedMap);
                    return true;
                }
            }
        }
        if (LobbyChrome.MAP_CARD.contains(canvas, mouseX, mouseY)) {
            cycleMap(1);
            return true;
        }
        if (LobbyChrome.BACK.contains(canvas, mouseX, mouseY)) {
            close();
            return true;
        }
        if (LobbyChrome.OPTIONS.contains(canvas, mouseX, mouseY)) {
            this.client.setScreen(new OptionsScreen(this, this.client.options));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(this.width, this.height);
        if (LobbyChrome.MAP_CARD.contains(canvas, mouseX, mouseY)) {
            cycleMap(amount >= 0.0D ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    private void cycleMap(int direction) {
        int index = ClientReadyMaps.ids().indexOf(this.selectedMap);
        int next = Math.floorMod(index + direction, ClientReadyMaps.ids().size());
        this.selectedMap = ClientReadyMaps.ids().get(next);
        this.hint = ClientReadyMaps.displayName(this.selectedMap);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_LEFT) {
            cycleMap(-1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT) {
            cycleMap(1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            LobbyStatus.View view = view();
            if (view.primaryEnabled()) {
                activate(view);
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void close() {
        ClientMatchmaking matchmaking = ClientMatchmaking.get();
        if (matchmaking.isQueueing()) {
            matchmaking.cancelQueueing();
        }
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    @Override
    public void tick() {
        super.tick();
        this.ticks++;
        ClientReadyMaps.refresh();
        recoverStaleMatch();
    }

    /**
     * A match connection that never became a world leaves the cache saying a
     * match is joining. Standing in this screen with no player and no play
     * connection proves the attempt is over, so clear it and let FIND MATCH
     * work again instead of freezing on an inert button.
     */
    private void recoverStaleMatch() {
        MinecraftClient client = this.client;
        if (client == null || client.player != null || client.getNetworkHandler() != null) {
            return;
        }
        ClientMatchmaking matchmaking = ClientMatchmaking.get();
        if (matchmaking.isQueueing()) {
            return;
        }
        ClientMatchCache cache = matchmaking.cache();
        ClientMatchCache.Phase phase = cache.phase();
        if (phase != ClientMatchCache.Phase.MATCH_FOUND
                && phase != ClientMatchCache.Phase.CONNECTING_TO_MATCH
                && phase != ClientMatchCache.Phase.IN_MATCH) {
            return;
        }
        cache.abandonHandoff();
        this.hint = "THE MATCH IS OVER  //  FIND MATCH AGAIN";
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void activate(LobbyStatus.View view) {
        switch (view.action()) {
            case FIND_MATCH -> ClientMatchmaking.get().startQueueing(this, this.selectedMap);
            case LEAVE_QUEUE -> ClientMatchmaking.get().cancelQueueing();
            case NONE -> {
                // The phase does not accept input; the label says so.
            }
        }
    }
}
