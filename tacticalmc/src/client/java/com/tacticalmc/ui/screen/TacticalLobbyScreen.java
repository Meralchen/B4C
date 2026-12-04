package com.tacticalmc.ui.screen;

import com.tacticalmc.arena.MapCatalog;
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
 * dark forest backdrop, an oversized MULTIPLAYER title, a live play strip, the
 * Quick Match card, true mode rules, the coordinator's ready deployment list
 * and a deployment-map card that cycles through the installed maps. The card
 * drives the same matchmaking state the queue uses, so choosing a map never
 * changes what the queue does.
 *
 * <p>When the socket reports a match, {@code ClientMatchmaking} swaps in the
 * countdown screen by itself; this screen only shows the transition first.
 */
@Environment(EnvType.CLIENT)
public final class TacticalLobbyScreen extends Screen {


    private static final TacticalUiKit.Rect VIDEO_QUICK =
            new TacticalUiKit.Rect(64, 218, 390, 136);
    private static final TacticalUiKit.Rect VIDEO_RULES =
            new TacticalUiKit.Rect(64, 378, 390, 250);
    private static final TacticalUiKit.Rect VIDEO_READY =
            new TacticalUiKit.Rect(872, 218, 344, 252);
    private static final TacticalUiKit.Rect VIDEO_MAP =
            new TacticalUiKit.Rect(872, 490, 344, 146);
    private static final TacticalUiKit.Rect VIDEO_BACK =
            new TacticalUiKit.Rect(64, 662, 118, 34);

    private final Screen parent;
    private String selectedMap = ClientReadyMaps.RANDOM.id();
    private String hint = "PICK A MAP OR QUEUE";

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
        // The lobby is its own front end: nothing from the screen below may show
        // through, not even in the letterbox bars a non-16:9 window gets around
        // the 1280x720 canvas.
        context.fill(0, 0, this.width, this.height, 0xFF05080A);
        renderVideo(context, mouseX, mouseY);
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
            drawPlayStrip(kit);

            drawQuickMatch(kit, view, canvas, mouseX, mouseY);
            drawRules(kit);
            drawReadyMaps(kit);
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
        kit.textRight(view.queued() ? "IN QUEUE" : "ONLINE", 1216, 64,
                TacticalUiKit.FONT_VIDEO_BODY, view.queued() ? TacticalUiKit.SUCCESS : TacticalUiKit.TEXT_DIM);
        kit.rule(1054, 84, 162, 1, 0x4DFFFFFF);
    }

    /** A status strip, not a tab bar: every value here is live queue/map state. */
    private void drawPlayStrip(TacticalUiKit kit) {
        kit.rule(0, 112, TacticalUiKit.CANVAS_WIDTH, 70, 0xB30A0E0F);
        kit.rule(0, 181, TacticalUiKit.CANVAS_WIDTH, 1, 0x4DFFFFFF);
        kit.text("PLAY", 64, 128, TacticalUiKit.FONT_VIDEO_TITLE, TacticalUiKit.TEXT);
        int ready = Math.max(0, ClientReadyMaps.entries().size() - 1);
        kit.textRight(ClientReadyMaps.fetched()
                        ? ready + " MAPS + RANDOM  //  READY"
                        : "CHECKING DEPLOYMENTS",
                1216, 132, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_MUTED);
        kit.rule(64, 157, 1152, 2, 0xFFB9E4E2);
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

    /** Real mode facts, not a list of unavailable playlists. */
    private void drawRules(TacticalUiKit kit) {
        kit.panel(VIDEO_RULES, 0xD9182021, 0x66FFFFFF, 0);
        kit.text("Match Rules", VIDEO_RULES.x() + 18, VIDEO_RULES.y() + 16,
                TacticalUiKit.FONT_VIDEO_TITLE, TacticalUiKit.TEXT);
        kit.rule(VIDEO_RULES.x() + 18, VIDEO_RULES.y() + 46, VIDEO_RULES.width() - 36, 1,
                0x4DFFFFFF);
        String[][] rules = {
                {"SQUADS", "6 V 6"},
                {"OBJECTIVE", "HOSTAGE RESCUE"},
                {"MAPS", "5 + RANDOM"},
                {"FORMAT", "FIRST TO 2"},
                {"RESPAWNS", "NEXT ROUND"}
        };
        for (int index = 0; index < rules.length; index++) {
            int rowY = (int) VIDEO_RULES.y() + 62 + index * 34;
            kit.text(rules[index][0], VIDEO_RULES.x() + 18, rowY,
                    TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
            kit.textRight(rules[index][1], VIDEO_RULES.right() - 18, rowY,
                    TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT);
            if (index < rules.length - 1) {
                kit.rule(VIDEO_RULES.x() + 18, rowY + 22, VIDEO_RULES.width() - 36, 1, 0x24FFFFFF);
            }
        }
    }

    /** The coordinator's ready map list, not a hard-coded challenge list. */
    private void drawReadyMaps(TacticalUiKit kit) {
        kit.panel(VIDEO_READY, 0xD9182021, 0x66FFFFFF, 0);
        kit.text("Ready Deployments", VIDEO_READY.x() + 18, VIDEO_READY.y() + 16,
                TacticalUiKit.FONT_VIDEO_TITLE, TacticalUiKit.TEXT);
        kit.rule(VIDEO_READY.x() + 18, VIDEO_READY.y() + 46, VIDEO_READY.width() - 36, 1,
                0x4DFFFFFF);
        List<com.tacticalmc.arena.MapCatalog.Entry> maps = ClientReadyMaps.entries();
        for (int index = 0; index < maps.size(); index++) {
            com.tacticalmc.arena.MapCatalog.Entry map = maps.get(index);
            int rowY = (int) VIDEO_READY.y() + 58 + index * 30;
            boolean ready = ClientReadyMaps.fetched();
            kit.rule(VIDEO_READY.x() + 18, rowY + 5, 6, 6,
                    ready ? TacticalUiKit.SUCCESS : 0x66FFFFFF);
            kit.text(shortName(map.name(), 220, kit, TacticalUiKit.FONT_VIDEO_BODY),
                    VIDEO_READY.x() + 34, rowY, TacticalUiKit.FONT_VIDEO_BODY,
                    ready ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_DIM);
            kit.textRight(ready ? "READY" : "CHECKING", VIDEO_READY.right() - 18, rowY,
                    TacticalUiKit.FONT_VIDEO_BODY,
                    ready ? TacticalUiKit.SUCCESS : TacticalUiKit.TEXT_DIM);
            if (index < maps.size() - 1) {
                kit.rule(VIDEO_READY.x() + 18, rowY + 22, VIDEO_READY.width() - 36, 1, 0x24FFFFFF);
            }
        }
    }

    /** The card label, with the yacht's long arena name shortened for the title row. */
    private String cardTitle() {
        if ("gta-5-galaxy-super-yacht".equals(this.selectedMap)) {
            return "GALAXY SUPER YACHT";
        }
        return ClientReadyMaps.displayName(this.selectedMap);
    }

    /** Each ready card carries art from its own world, not the chalet fallback. */
    private String cardTexture() {
        return switch (this.selectedMap) {
            case "house" -> "textures/ui/card_house.jpg";
            case "gta-5-galaxy-super-yacht" -> "textures/ui/card_yacht.jpg";
            case "frutiger-aero-mall-1-1" -> "textures/ui/card_mall.jpg";
            case "frutiger-aero-spawn" -> "textures/ui/card_spawn.jpg";
            default -> "textures/ui/card_random.jpg";
        };
    }

    private void drawVideoMapCard(TacticalUiKit kit, TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        boolean hovered = VIDEO_MAP.contains(canvas, mouseX, mouseY);
        kit.panel(VIDEO_MAP, hovered ? 0xE0202929 : 0xD9182021,
                hovered ? 0xFFB9E4E2 : 0x66FFFFFF, 0);
        kit.image(TacticalUiKit.asset(cardTexture()),
                new TacticalUiKit.Rect(VIDEO_MAP.x(), VIDEO_MAP.bottom() - 74,
                        VIDEO_MAP.width(), 74));
        // Keep the art readable: only a thin fade behind the cycle hint, not a
        // full-width darkening that turned every card into a black rectangle.
        kit.rule(VIDEO_MAP.x(), VIDEO_MAP.bottom() - 20, VIDEO_MAP.width(), 20, 0x990A0E0F);
        kit.text("DEPLOYMENT MAP", VIDEO_MAP.x() + 18, VIDEO_MAP.y() + 12,
                TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
        kit.text(shortName(cardTitle(), Math.round(VIDEO_MAP.width()) - 36,
                        kit, TacticalUiKit.FONT_VIDEO_TITLE),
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
        kit.rule(VIDEO_BACK.x(), VIDEO_BACK.y(), VIDEO_BACK.width(), VIDEO_BACK.height(),
                backHovered ? 0xD02B3334 : 0xC81A2021);
        kit.text("BACK", VIDEO_BACK.x() + 16, VIDEO_BACK.y() + 9,
                TacticalUiKit.FONT_VIDEO_BODY, backHovered ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_MUTED);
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
        return mouseClickedVideo(mouseX, mouseY, canvas);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(this.width, this.height);
        if (VIDEO_MAP.contains(canvas, mouseX, mouseY)) {
            cycleMap(amount >= 0.0D ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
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
        // The play strip, rules and ready-map list are read-only status. The
        // dot strip picks a card directly: one dot per ready map, so a map that
        // sits at the end of the strip is one click away instead of five.
        double localX = (mouseX - canvas.offsetX()) / canvas.scale();
        double localY = (mouseY - canvas.offsetY()) / canvas.scale();
        int dots = ClientReadyMaps.entries().size();
        for (int dot = 0; dot < dots; dot++) {
            double dotX = VIDEO_MAP.x() + 18 + dot * 14;
            double dotY = VIDEO_MAP.bottom() - 17;
            if (localX >= dotX && localX <= dotX + 7 && localY >= dotY && localY <= dotY + 7) {
                this.selectedMap = ClientReadyMaps.ids().get(dot);
                this.hint = ClientReadyMaps.displayName(this.selectedMap);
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
        return super.mouseClicked(mouseX, mouseY, 0);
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
