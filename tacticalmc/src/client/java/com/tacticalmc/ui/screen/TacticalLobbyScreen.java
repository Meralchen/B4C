package com.tacticalmc.ui.screen;

import com.tacticalmc.arena.MapCatalog;
import com.tacticalmc.client.ClientUiSettings;
import com.tacticalmc.matchmaking.ClientReadyMaps;
import com.tacticalmc.config.ModConfigs;
import com.tacticalmc.matchmaking.ClientMatchCache;
import com.tacticalmc.matchmaking.ClientMatchmaking;
import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * The multiplayer lobby.
 *
 * <p>The default {@code VIDEO} presentation follows the reference footage: a
 * dark forest backdrop, an oversized MULTIPLAYER title, a top tab strip, the
 * Quick Match card with the other playlists stacked beneath it, daily
 * challenges on the right and a deployment-map card that cycles through the
 * installed maps. {@code NATIVE} keeps the original centered queue panel and
 * bottom map rail. Both views drive the same matchmaking state, so switching
 * the look never changes what the queue does.
 *
 * <p>When the socket reports a match, {@code ClientMatchmaking} swaps in the
 * countdown screen by itself; this screen only shows the transition first.
 */
@Environment(EnvType.CLIENT)
public final class TacticalLobbyScreen extends Screen {
    private static final int PANEL_X = 320;
    private static final int PANEL_Y = 150;
    private static final int PANEL_WIDTH = 640;
    private static final int PANEL_HEIGHT = 330;
    private static final int COUNT_Y = 232;
    private static final int BAR_X = 400;
    private static final int BAR_Y = 316;
    private static final int BAR_WIDTH = 480;
    private static final int BAR_HEIGHT = 10;
    private static final int SEAT_Y = 344;
    private static final int SEAT_SIZE = 26;
    private static final int SEAT_GAP = 6;
    private static final int STATUS_Y = 388;
    private static final int BUTTON_Y = 418;
    private static final int BUTTON_HEIGHT = 36;
    private static final int MAP_STRIP_X = 48;
    private static final int MAP_STRIP_Y = 514;
    private static final int MAP_STRIP_WIDTH = 1184;
    private static final int MAP_STRIP_HEIGHT = 108;
    private static final int MAP_CARD_WIDTH = 252;
    private static final int MAP_CARD_GAP = 12;

    private static final TacticalUiKit.Rect PRIMARY =
            new TacticalUiKit.Rect(440, BUTTON_Y, 240, BUTTON_HEIGHT);
    private static final TacticalUiKit.Rect SECONDARY =
            new TacticalUiKit.Rect(700, BUTTON_Y, 140, BUTTON_HEIGHT);
    private static final TacticalUiKit.Rect NATIVE_SETTINGS =
            new TacticalUiKit.Rect(824, BUTTON_Y, 120, BUTTON_HEIGHT);

    private static final TacticalUiKit.Rect VIDEO_QUICK =
            new TacticalUiKit.Rect(64, 218, 390, 136);
    private static final List<TacticalUiKit.Rect> VIDEO_MODES = List.of(
            new TacticalUiKit.Rect(64, 378, 390, 54),
            new TacticalUiKit.Rect(64, 446, 390, 54),
            new TacticalUiKit.Rect(64, 514, 390, 54),
            new TacticalUiKit.Rect(64, 582, 390, 54));
    private static final TacticalUiKit.Rect VIDEO_DAILY =
            new TacticalUiKit.Rect(872, 218, 344, 252);
    private static final TacticalUiKit.Rect VIDEO_MAP =
            new TacticalUiKit.Rect(872, 490, 344, 146);
    private static final TacticalUiKit.Rect VIDEO_BACK =
            new TacticalUiKit.Rect(64, 662, 118, 34);
    private static final TacticalUiKit.Rect VIDEO_OPTIONS =
            new TacticalUiKit.Rect(192, 662, 142, 34);
    private static final List<TacticalUiKit.Rect> VIDEO_TABS = List.of(
            new TacticalUiKit.Rect(64, 120, 190, 52),
            new TacticalUiKit.Rect(264, 120, 190, 52),
            new TacticalUiKit.Rect(464, 120, 190, 52),
            new TacticalUiKit.Rect(664, 120, 190, 52));

    private final Screen parent;
    private int mapScroll;
    private String selectedMap = ClientReadyMaps.RANDOM.id();
    private String hint = "SELECT A PLAYLIST";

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
        if (ClientUiSettings.video()) {
            renderVideo(context, mouseX, mouseY);
        } else {
            renderNative(context, mouseX, mouseY);
        }
    }

    private void renderNative(DrawContext context, int mouseX, int mouseY) {
        LobbyStatus.View view = view();
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            TacticalUiKit.Canvas canvas = kit.canvas();
            kit.dim(TacticalUiKit.BACKDROP);
            kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, 4, TacticalUiKit.ACCENT);

            kit.logo(48, 22, 42);
            kit.text("MULTIPLAYER", 104, 18, TacticalUiKit.FONT_DISPLAY, TacticalUiKit.TEXT);
            kit.text("B4C TAXTIXLEMC", 104, 66, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);
            kit.textRight("QUICK MATCH  //  HOSTAGE RESCUE", 1232, 34,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            kit.rule(48, 90, 1184, 2, TacticalUiKit.ACCENT);
            kit.textCentered("COORDINATOR  " + endpoint(), 640, 118,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);

            kit.panel(new TacticalUiKit.Rect(PANEL_X, PANEL_Y, PANEL_WIDTH, PANEL_HEIGHT));
            kit.cornerTicks(new TacticalUiKit.Rect(PANEL_X, PANEL_Y, PANEL_WIDTH, PANEL_HEIGHT),
                    18, 0x803EA6FF);
            kit.text("QUICK MATCH  //  HOSTAGE RESCUE", PANEL_X + 32, PANEL_Y + 24,
                    TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
            kit.textRight("6v6", PANEL_X + PANEL_WIDTH - 32, PANEL_Y + 24,
                    TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT_DIM);

            kit.textCentered(view.filledSeats() + " / " + view.totalSeats(), 640, COUNT_Y,
                    TacticalUiKit.FONT_NUMBER, TacticalUiKit.TEXT);
            kit.textCentered("PLAYERS IN QUEUE", 640, COUNT_Y + 40,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);

            kit.bar(new TacticalUiKit.Rect(BAR_X, BAR_Y, BAR_WIDTH, BAR_HEIGHT), view.progress());

            drawSeats(kit, view);
            kit.textCentered(view.status(), 640, STATUS_Y,
                    TacticalUiKit.FONT_BODY, toneColor(view.tone()));

            kit.button(PRIMARY, view.primaryLabel(),
                    buttonState(view.primaryEnabled(), PRIMARY, canvas, mouseX, mouseY));
            kit.button(SECONDARY, "BACK",
                    buttonState(true, SECONDARY, canvas, mouseX, mouseY));
            kit.button(NATIVE_SETTINGS, "SETTINGS",
                    buttonState(true, NATIVE_SETTINGS, canvas, mouseX, mouseY),
                    TacticalUiKit.TEXT_MUTED);

            drawMapStrip(kit, mouseX, mouseY);
            kit.text(view.hint(), 48, 676, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            kit.textRight(endpoint(), 1232, 676, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
        }
    }

    private void renderVideo(DrawContext context, int mouseX, int mouseY) {
        LobbyStatus.View view = view();
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            TacticalUiKit.Canvas canvas = kit.canvas();
            kit.image(TacticalUiKit.asset("textures/ui/lobby_operator.jpg"),
                    new TacticalUiKit.Rect(0, 0, TacticalUiKit.CANVAS_WIDTH, TacticalUiKit.CANVAS_HEIGHT));
            kit.context().fillGradient(0, 0, TacticalUiKit.CANVAS_WIDTH, TacticalUiKit.CANVAS_HEIGHT,
                    0x8A101718, 0xD8080C0C);
            kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, 3, 0xFFB9E4E2);

            kit.text("MULTIPLAYER", 64, 18, 6.1F, TacticalUiKit.TEXT);
            kit.text("B4C  //  HOSTAGE RESCUE", 66, 88, TacticalUiKit.FONT_VIDEO_SECTION,
                    TacticalUiKit.TEXT_MUTED);
            drawProfileBadge(kit, view);
            drawVideoTabs(kit, canvas, mouseX, mouseY);

            drawQuickMatch(kit, view, canvas, mouseX, mouseY);
            drawVideoModes(kit, canvas, mouseX, mouseY);
            drawDailyChallenges(kit);
            drawVideoMapCard(kit, canvas, mouseX, mouseY);

            kit.text(shortName(this.hint, 250, kit, TacticalUiKit.FONT_VIDEO_BODY), 300, 642,
                    TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
            kit.textRight(endpoint(), 852, 642, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
            drawVideoBottomButtons(kit, canvas, mouseX, mouseY);
        }
    }

    private void drawProfileBadge(TacticalUiKit kit, LobbyStatus.View view) {
        String name = this.client != null && this.client.player != null
                ? this.client.player.getGameProfile().getName()
                : (this.client != null && this.client.getSession() != null
                ? this.client.getSession().getUsername() : "PROFILE");
        kit.textRight("B4C", 1216, 24, TacticalUiKit.FONT_VIDEO_SECTION, TacticalUiKit.TEXT);
        kit.textRight(name, 1216, 44, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_MUTED);
        // Level badge and experience line from the reference's top-right profile.
        kit.textRight("1", 1042, 24, TacticalUiKit.FONT_VIDEO_NUMBER, TacticalUiKit.TEXT);
        kit.rule(1054, 58, 162, 8, 0x664A5A5C);
        kit.rule(1054, 58, 76, 8, 0xFFB9E4E2);
        kit.textRight(view.queued() ? "IN QUEUE" : "ONLINE", 1216, 72,
                TacticalUiKit.FONT_VIDEO_BODY, view.queued() ? TacticalUiKit.SUCCESS : TacticalUiKit.TEXT_DIM);
        kit.rule(1054, 88, 162, 1, 0x4DFFFFFF);
    }

    private void drawVideoTabs(TacticalUiKit kit, TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        kit.rule(0, 112, TacticalUiKit.CANVAS_WIDTH, 70, 0xB30A0E0F);
        kit.rule(0, 181, TacticalUiKit.CANVAS_WIDTH, 1, 0x4DFFFFFF);
        String[] labels = {"PLAY", "WEAPONS", "CAREER", "STORE"};
        for (int index = 0; index < VIDEO_TABS.size(); index++) {
            TacticalUiKit.Rect tab = VIDEO_TABS.get(index);
            boolean active = index == 0;
            boolean hovered = tab.contains(canvas, mouseX, mouseY);
            int fill = active ? 0xB33A4344 : hovered ? 0x4D1E2425 : 0x1A0A0E0F;
            kit.rule(tab.x(), tab.y(), tab.width(), tab.height(), fill);
            if (active) {
                kit.rule(tab.x(), tab.bottom() - 3, tab.width(), 3, 0xFFB9E4E2);
            }
            kit.text(labels[index], tab.x() + 20, tab.y() + 13, TacticalUiKit.FONT_VIDEO_TITLE,
                    active ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_MUTED);
        }
    }

    private void drawQuickMatch(TacticalUiKit kit, LobbyStatus.View view,
                                TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        boolean hovered = VIDEO_QUICK.contains(canvas, mouseX, mouseY);
        boolean queued = view.queued();
        int border = queued ? TacticalUiKit.SUCCESS : hovered ? 0xFFB9E4E2 : 0x99FFFFFF;
        kit.panel(VIDEO_QUICK, queued ? 0xE01A2724 : hovered ? 0xE0283030 : 0xD9182021,
                border, queued ? TacticalUiKit.SUCCESS : 0);
        kit.image(TacticalUiKit.asset("textures/ui/operator_card.jpg"),
                new TacticalUiKit.Rect(VIDEO_QUICK.right() - 176, VIDEO_QUICK.y(),
                        176, VIDEO_QUICK.height()));
        kit.rule(VIDEO_QUICK.right() - 176, VIDEO_QUICK.y(), 176, VIDEO_QUICK.height(), 0x99101616);
        kit.rule(VIDEO_QUICK.right() - 176, VIDEO_QUICK.y(), 2, VIDEO_QUICK.height(), border);

        kit.text("Quick Match", VIDEO_QUICK.x() + 18, VIDEO_QUICK.y() + 20,
                2.5F, TacticalUiKit.TEXT);
        kit.text("HOSTAGE RESCUE", VIDEO_QUICK.x() + 22, VIDEO_QUICK.y() + 58,
                TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_MUTED);
        kit.text(view.filledSeats() + " / " + view.totalSeats() + "  //  6v6",
                VIDEO_QUICK.x() + 22, VIDEO_QUICK.y() + 79,
                TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
        kit.text(view.status(), VIDEO_QUICK.x() + 22, VIDEO_QUICK.y() + 100,
                TacticalUiKit.FONT_VIDEO_BODY, toneColor(view.tone()));
        kit.text(queued ? "LEAVE QUEUE" : view.primaryLabel(), VIDEO_QUICK.x() + 22,
                VIDEO_QUICK.y() + 118, TacticalUiKit.FONT_VIDEO_SECTION,
                queued ? TacticalUiKit.SUCCESS : view.primaryEnabled()
                        ? TacticalUiKit.ACCENT : TacticalUiKit.TEXT_DIM);
        if (view.primaryEnabled() && hovered) {
            kit.rule(VIDEO_QUICK.x(), VIDEO_QUICK.y(), 5, VIDEO_QUICK.height(), border);
        }
    }

    private void drawVideoModes(TacticalUiKit kit, TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        String[] labels = {"Deathmatch", "Competitive", "Practice Range", "Custom Game"};
        for (int index = 0; index < VIDEO_MODES.size(); index++) {
            TacticalUiKit.Rect rect = VIDEO_MODES.get(index);
            boolean hovered = rect.contains(canvas, mouseX, mouseY);
            kit.rule(rect.x(), rect.y(), rect.width(), rect.height(),
                    hovered ? 0xD02B3334 : 0xC81A2021);
            kit.rule(rect.x(), rect.y(), rect.width(), 1, hovered ? 0xAAFFFFFF : 0x3DFFFFFF);
            kit.rule(rect.x(), rect.bottom() - 1, rect.width(), 1, 0x3DFFFFFF);
            kit.text(labels[index], rect.x() + 20, rect.y() + 13, TacticalUiKit.FONT_VIDEO_TITLE,
                    hovered ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_MUTED);
            // One short status for every row: a wider string ran into the
            // title at the default window size.
            kit.textRight("COMING SOON", rect.right() - 14, rect.y() + 20,
                    TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
        }
    }

    private void drawDailyChallenges(TacticalUiKit kit) {
        kit.panel(VIDEO_DAILY, 0xD9182021, 0x66FFFFFF, 0);
        kit.text("Daily Challenges", VIDEO_DAILY.x() + 18, VIDEO_DAILY.y() + 16,
                TacticalUiKit.FONT_VIDEO_TITLE, TacticalUiKit.TEXT);
        kit.rule(VIDEO_DAILY.x() + 18, VIDEO_DAILY.y() + 46, VIDEO_DAILY.width() - 36, 1,
                0x4DFFFFFF);
        String[] challenges = {"Win a public match", "Rescue the hostage", "Play with a squad"};
        for (int index = 0; index < challenges.length; index++) {
            int rowY = Math.round(VIDEO_DAILY.y()) + 58 + index * 52;
            kit.rule(VIDEO_DAILY.x() + 18, rowY + 28, VIDEO_DAILY.width() - 36, 1, 0x24FFFFFF);
            kit.rule(VIDEO_DAILY.x() + 18, rowY + 1, 12, 1, 0x66FFFFFF);
            kit.rule(VIDEO_DAILY.x() + 18, rowY + 12, 12, 1, 0x66FFFFFF);
            kit.rule(VIDEO_DAILY.x() + 18, rowY + 1, 1, 12, 0x66FFFFFF);
            kit.rule(VIDEO_DAILY.x() + 29, rowY + 1, 1, 12, 0x66FFFFFF);
            kit.text(challenges[index], VIDEO_DAILY.x() + 40, rowY,
                    TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_MUTED);
            kit.textRight("—", VIDEO_DAILY.right() - 20, rowY,
                    TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
            kit.rule(VIDEO_DAILY.x() + 40, rowY + 18, 188, 3, 0x663A4446);
        }
    }

    private void drawVideoMapCard(TacticalUiKit kit, TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        boolean hovered = VIDEO_MAP.contains(canvas, mouseX, mouseY);
        kit.panel(VIDEO_MAP, hovered ? 0xE0202929 : 0xD9182021,
                hovered ? 0xFFB9E4E2 : 0x66FFFFFF, 0);
        kit.image(TacticalUiKit.asset("textures/ui/card_chalet.jpg"),
                new TacticalUiKit.Rect(VIDEO_MAP.x(), VIDEO_MAP.bottom() - 74,
                        VIDEO_MAP.width(), 74));
        kit.rule(VIDEO_MAP.x(), VIDEO_MAP.bottom() - 74, VIDEO_MAP.width(), 74, 0xB30A0E0F);
        kit.text("DEPLOYMENT MAP", VIDEO_MAP.x() + 18, VIDEO_MAP.y() + 12,
                TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
        kit.text(shortName(ClientReadyMaps.displayName(this.selectedMap),
                        Math.round(VIDEO_MAP.width()) - 36, kit, TacticalUiKit.FONT_VIDEO_TITLE),
                VIDEO_MAP.x() + 18, VIDEO_MAP.y() + 30, TacticalUiKit.FONT_VIDEO_TITLE,
                TacticalUiKit.TEXT);
        int index = ClientReadyMaps.ids().indexOf(this.selectedMap);
        kit.text(this.selectedMap.isEmpty()
                        ? "HOSTAGE RESCUE  //  SURPRISE ME"
                        : "HOSTAGE RESCUE  //  READY",
                VIDEO_MAP.x() + 18, VIDEO_MAP.y() + 58, TacticalUiKit.FONT_VIDEO_BODY,
                TacticalUiKit.TEXT_MUTED);
        kit.textRight("CLICK TO CYCLE", VIDEO_MAP.right() - 18,
                VIDEO_MAP.bottom() - 20, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT);
        for (int dot = 0; dot < ClientReadyMaps.entries().size(); dot++) {
            kit.rule(VIDEO_MAP.x() + 18 + dot * 14, VIDEO_MAP.bottom() - 17, 7, 7,
                    dot == index ? 0xFFB9E4E2 : 0x665F6C6D);
        }
    }

    private void drawVideoBottomButtons(TacticalUiKit kit, TacticalUiKit.Canvas canvas,
                                        int mouseX, int mouseY) {
        boolean backHovered = VIDEO_BACK.contains(canvas, mouseX, mouseY);
        boolean optionsHovered = VIDEO_OPTIONS.contains(canvas, mouseX, mouseY);
        kit.rule(VIDEO_BACK.x(), VIDEO_BACK.y(), VIDEO_BACK.width(), VIDEO_BACK.height(),
                backHovered ? 0xD02B3334 : 0xC81A2021);
        kit.rule(VIDEO_OPTIONS.x(), VIDEO_OPTIONS.y(), VIDEO_OPTIONS.width(), VIDEO_OPTIONS.height(),
                optionsHovered ? 0xD02B3334 : 0xC81A2021);
        kit.text("BACK", VIDEO_BACK.x() + 16, VIDEO_BACK.y() + 9,
                TacticalUiKit.FONT_VIDEO_BODY, backHovered ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_MUTED);
        kit.text("OPTIONS", VIDEO_OPTIONS.x() + 16, VIDEO_OPTIONS.y() + 9,
                TacticalUiKit.FONT_VIDEO_BODY, optionsHovered ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_MUTED);
    }

    /** The native horizontal map rail: every bundled map can be scrolled through and selected. */
    private void drawMapStrip(TacticalUiKit kit, int mouseX, int mouseY) {
        kit.text("DEPLOYMENT MAPS", MAP_STRIP_X, MAP_STRIP_Y - 28,
                TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
        kit.textRight("SCROLL TO BROWSE  //  " + ClientReadyMaps.entries().size() + " READY",
                1232, MAP_STRIP_Y - 26, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
        TacticalUiKit.Canvas canvas = kit.canvas();
        kit.clip(new TacticalUiKit.Rect(MAP_STRIP_X, MAP_STRIP_Y,
                MAP_STRIP_WIDTH, MAP_STRIP_HEIGHT));
        int x = MAP_STRIP_X - this.mapScroll;
        for (MapCatalog.Entry entry : ClientReadyMaps.entries()) {
            int cardX = x;
            if (cardX + MAP_CARD_WIDTH > MAP_STRIP_X
                    && cardX < MAP_STRIP_X + MAP_STRIP_WIDTH) {
                boolean selected = entry.id().equals(this.selectedMap);
                boolean hovered = new TacticalUiKit.Rect(cardX, MAP_STRIP_Y,
                        MAP_CARD_WIDTH, MAP_STRIP_HEIGHT).contains(canvas, mouseX, mouseY);
                int border = selected ? TacticalUiKit.ACCENT
                        : hovered ? TacticalUiKit.TEXT_MUTED : TacticalUiKit.BORDER;
                int fill = selected ? 0xFF1C3448 : hovered ? 0xFF20262D : 0xFF121A22;
                kit.panel(new TacticalUiKit.Rect(cardX, MAP_STRIP_Y,
                        MAP_CARD_WIDTH, MAP_STRIP_HEIGHT), fill, border,
                        selected ? TacticalUiKit.ACCENT : 0);
                kit.text(shortName(entry.name(), MAP_CARD_WIDTH - 28, kit, TacticalUiKit.FONT_SECTION),
                        cardX + 14, MAP_STRIP_Y + 16, TacticalUiKit.FONT_SECTION,
                        selected ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_MUTED);
                kit.text(entry.id().isEmpty() ? "ANY VALIDATED MAP" : "HOSTAGE RESCUE",
                        cardX + 14, MAP_STRIP_Y + 48,
                        TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
                // Only maps the coordinator validated are listed; the first card
                // spins a random pick from that same list.
                String badge = entry.id().isEmpty() ? "RANDOM"
                        : ClientReadyMaps.fetched() ? "READY" : "CHECKING";
                kit.text(selected ? "SELECTED" : badge, cardX + 14,
                        MAP_STRIP_Y + MAP_STRIP_HEIGHT - 26, TacticalUiKit.FONT_BODY,
                        selected ? TacticalUiKit.ACCENT : TacticalUiKit.TEXT_MUTED);
            }
            x += MAP_CARD_WIDTH + MAP_CARD_GAP;
        }
        kit.unclip();
        int maxScroll = mapScrollLimit();
        if (maxScroll > 0) {
            int trackWidth = 160;
            float fraction = (float) this.mapScroll / (float) maxScroll;
            int thumbX = MAP_STRIP_X + Math.round((MAP_STRIP_WIDTH - trackWidth) * fraction);
            kit.rule(MAP_STRIP_X, MAP_STRIP_Y + MAP_STRIP_HEIGHT + 8,
                    MAP_STRIP_WIDTH, 1.0F, TacticalUiKit.TRACK);
            kit.rule(thumbX, MAP_STRIP_Y + MAP_STRIP_HEIGHT + 7,
                    trackWidth, 3.0F, TacticalUiKit.ACCENT);
        }
    }

    private int mapScrollLimit() {
        int total = ClientReadyMaps.entries().size() * MAP_CARD_WIDTH
                + (ClientReadyMaps.entries().size() - 1) * MAP_CARD_GAP;
        return Math.max(0, total - MAP_STRIP_WIDTH);
    }

    /** Fits a map name in {@code maxWidth} using the font it is actually drawn in. */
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

    private void drawSeats(TacticalUiKit kit, LobbyStatus.View view) {
        int seats = view.totalSeats();
        int rowWidth = seats * SEAT_SIZE + (seats - 1) * SEAT_GAP;
        int startX = (TacticalUiKit.CANVAS_WIDTH - rowWidth) / 2;
        for (int index = 0; index < seats; index++) {
            TacticalUiKit.Rect seat = new TacticalUiKit.Rect(
                    startX + index * (SEAT_SIZE + SEAT_GAP), SEAT_Y, SEAT_SIZE, SEAT_SIZE);
            boolean filled = index < view.filledSeats();
            kit.panel(seat, filled ? 0xFF1C3448 : 0xFF121A22,
                    filled ? TacticalUiKit.ACCENT : TacticalUiKit.BORDER, 0);
            if (filled) {
                kit.rule(seat.x() + 5, seat.bottom() - 6, SEAT_SIZE - 10, 2, TacticalUiKit.ACCENT);
            }
        }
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

    private static String endpoint() {
        ModConfigs.Config config = ModConfigs.get();
        return config.matchmakingHost + ":" + config.matchmakingPort;
    }

    private static TacticalUiKit.ButtonState buttonState(
            boolean enabled, TacticalUiKit.Rect rect, TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        if (!enabled) {
            return TacticalUiKit.ButtonState.DISABLED;
        }
        return rect.contains(canvas, mouseX, mouseY)
                ? TacticalUiKit.ButtonState.HOVERED
                : TacticalUiKit.ButtonState.NORMAL;
    }

    private static int toneColor(LobbyStatus.Tone tone) {
        return switch (tone) {
            case ALERT -> TacticalUiKit.DANGER;
            case SUCCESS -> TacticalUiKit.SUCCESS;
            case NEUTRAL -> TacticalUiKit.TEXT_MUTED;
        };
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(this.width, this.height);
        if (ClientUiSettings.video()) {
            return mouseClickedVideo(mouseX, mouseY, canvas);
        }
        LobbyStatus.View view = view();
        double localX = (mouseX - canvas.offsetX()) / canvas.scale();
        double localY = (mouseY - canvas.offsetY()) / canvas.scale();
        if (localY >= MAP_STRIP_Y && localY <= MAP_STRIP_Y + MAP_STRIP_HEIGHT
                && localX >= MAP_STRIP_X && localX <= MAP_STRIP_X + MAP_STRIP_WIDTH) {
            int index = (int) ((localX + this.mapScroll - MAP_STRIP_X)
                    / (MAP_CARD_WIDTH + MAP_CARD_GAP));
            if (index >= 0 && index < ClientReadyMaps.entries().size()) {
                this.selectedMap = ClientReadyMaps.entries().get(index).id();
                return true;
            }
        }
        if (PRIMARY.contains(canvas, mouseX, mouseY)) {
            if (view.primaryEnabled()) {
                activate(view);
            }
            return true;
        }
        if (SECONDARY.contains(canvas, mouseX, mouseY)) {
            close();
            return true;
        }
        if (NATIVE_SETTINGS.contains(canvas, mouseX, mouseY)) {
            if (this.client != null) {
                this.client.setScreen(new UiSettingsScreen(this));
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean mouseClickedVideo(double mouseX, double mouseY, TacticalUiKit.Canvas canvas) {
        LobbyStatus.View view = view();
        if (VIDEO_QUICK.contains(canvas, mouseX, mouseY)) {
            if (view.primaryEnabled()) {
                activate(view);
            } else {
                this.hint = view.status();
            }
            return true;
        }
        for (int index = 0; index < VIDEO_MODES.size(); index++) {
            if (VIDEO_MODES.get(index).contains(canvas, mouseX, mouseY)) {
                this.hint = index == 0
                        ? "DEATHMATCH IS NOT THE LIVE PLAYLIST"
                        : "QUICK MATCH IS THE ONLY LIVE PLAYLIST";
                return true;
            }
        }
        for (int index = 0; index < VIDEO_TABS.size(); index++) {
            if (VIDEO_TABS.get(index).contains(canvas, mouseX, mouseY)) {
                this.hint = index == 0
                        ? "QUICK MATCH IS THE LIVE PLAYLIST"
                        : "THAT TAB IS NOT PART OF THIS BUILD";
                return true;
            }
        }
        // The dot strip picks a card directly: one dot per ready map, so a map
        // that sits at the end of the strip is one click away instead of five.
        double localX = (mouseX - canvas.offsetX()) / canvas.scale();
        double localY = (mouseY - canvas.offsetY()) / canvas.scale();
        int dots = ClientReadyMaps.entries().size();
        for (int dot = 0; dot < dots; dot++) {
            double dotX = VIDEO_MAP.x() + 18 + dot * 14;
            double dotY = VIDEO_MAP.bottom() - 17;
            if (localX >= dotX && localX <= dotX + 7 && localY >= dotY && localY <= dotY + 7) {
                this.selectedMap = ClientReadyMaps.ids().get(dot);
                this.hint = "MAP PREVIEW  //  " + ClientReadyMaps.displayName(this.selectedMap);
                return true;
            }
        }
        if (VIDEO_MAP.contains(canvas, mouseX, mouseY)) {
            cycleMap(1);
            return true;
        }
        if (VIDEO_BACK.contains(canvas, mouseX, mouseY)) {
            close();
            return true;
        }
        if (VIDEO_OPTIONS.contains(canvas, mouseX, mouseY)) {
            if (this.client != null) {
                this.client.setScreen(new UiSettingsScreen(this));
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, 0);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(this.width, this.height);
        if (ClientUiSettings.video()) {
            if (VIDEO_MAP.contains(canvas, mouseX, mouseY)) {
                cycleMap(amount >= 0.0D ? 1 : -1);
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, amount);
        }
        double localX = (mouseX - canvas.offsetX()) / canvas.scale();
        double localY = (mouseY - canvas.offsetY()) / canvas.scale();
        if (localX >= MAP_STRIP_X && localX <= MAP_STRIP_X + MAP_STRIP_WIDTH
                && localY >= MAP_STRIP_Y - 34
                && localY <= MAP_STRIP_Y + MAP_STRIP_HEIGHT + 18) {
            this.mapScroll = Math.max(0, Math.min(mapScrollLimit(),
                    this.mapScroll - (int) Math.round(amount * 84.0D)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    private void cycleMap(int direction) {
        int index = ClientReadyMaps.ids().indexOf(this.selectedMap);
        int next = Math.floorMod(index + direction, ClientReadyMaps.ids().size());
        this.selectedMap = ClientReadyMaps.ids().get(next);
        this.hint = "MAP PREVIEW  //  " + ClientReadyMaps.displayName(this.selectedMap);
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

    /** Leaving the screen always leaves the queue. */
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
        // Maps validate one after another while this screen is open, so keep
        // asking: a map that finishes its boot check after the lobby opened must
        // still reach the card. refresh() throttles itself.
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
            // A live queue owns the card, including its waiting label.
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
