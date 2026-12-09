package com.tacticalmc.matchmaking;

import com.tacticalmc.ui.TacticalUiKit;
import com.tacticalmc.ui.screen.LobbyChrome;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Locale;

/**
 * The 3-2-1 overlay between matchmaking and the game server. It draws the found
 * match (map, team, roster size and address), counts down from the coordinator's
 * advertised seconds and then hands over to {@link ConnectScreen}.
 *
 * <p>Drawn with raw {@link DrawContext} primitives: no vanilla widgets, no
 * {@code renderBackground}, no buttons.
 */
@Environment(EnvType.CLIENT)
public final class MatchCountdownScreen extends Screen {
    private static final int BACKDROP = 0xE60A0C10;
    private static final String SERVER_NAME = "B4C TaxtixleMC";

    private final ClientMatchCache cache;
    private final Screen parent;
    private boolean connectStarted;

    public MatchCountdownScreen(ClientMatchCache cache, Screen parent) {
        super(Text.literal("Match found"));
        this.cache = cache;
        this.parent = parent;
    }

    /** Where a failed match connection returns. */
    public Screen parentScreen() {
        return this.parent;
    }

    @Override
    public void tick() {
        ClientMatchCache.MatchTicket ticket = this.cache.ticket();
        if (ticket == null) {
            this.client.setScreen(this.parent);
            return;
        }
        if (!this.connectStarted && this.cache.remainingCountdownMillis() <= 0L) {
            connectToMatch(ticket);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderVideo(context);
    }


    /**
     * The reference's MATCH FOUND state, frame for frame: the MULTIPLAYER menu
     * stays on screen, dimmed, and a cyan MATCH FOUND line sits over it with a
     * progress bar that carries the 3-2-1 countdown in its middle. Nothing is
     * replaced by a modal of our own.
     */
    private void renderVideo(DrawContext context) {
        ClientMatchCache.MatchTicket ticket = this.cache.ticket();
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            LobbyChrome.background(kit);
            LobbyChrome.title(kit);
            for (int index = 0; index < LobbyChrome.TABS.length; index++) {
                LobbyChrome.tab(kit, LobbyChrome.TABS[index], LobbyChrome.TAB_LABELS[index],
                        index == 0);
            }
            LobbyChrome.stack(kit, LobbyChrome.STACK_RECTS, LobbyChrome.STACK_LABELS, 0);
            kit.dim(0xA6050A0C);

            if (ticket == null) {
                kit.dim(BACKDROP);
                return;
            }

            int seconds = Math.max(1, this.cache.remainingCountdownSeconds());
            kit.textCentered("MATCH FOUND", 640, 236, 7.0F, TacticalUiKit.VIDEO_BLUE);

            TacticalUiKit.Rect bar = new TacticalUiKit.Rect(340, 300, 600, 16);
            kit.rule(bar.x(), bar.y(), bar.width(), bar.height(), 0xFF0B0F11);
            kit.rule(bar.x(), bar.y(), Math.max(2.0F, bar.width() * (float) this.cache.countdownProgress()),
                    bar.height(), TacticalUiKit.VIDEO_BLUE);
            float gap = 64.0F;
            kit.rule(640 - gap / 2, bar.y(), gap, bar.height(), 0xE60A0E10);
            kit.textCentered(Integer.toString(seconds), 640,
                    bar.y() + bar.height() / 2.0F - kit.textHeight(4.2F) / 2.0F, 4.2F,
                    TacticalUiKit.TEXT);

            kit.textCentered(ticket.mapId().toUpperCase(Locale.ROOT), 640, 340,
                    TacticalUiKit.FONT_VIDEO_NUMBER, TacticalUiKit.TEXT);
            kit.textCentered(ticket.team() + "  //  " + ticket.players().size() + " PLAYERS", 640,
                    388, TacticalUiKit.FONT_VIDEO_BODY, 0xCCD3E0DA);
            kit.textCentered("JOINING " + ticket.addressLabel().toUpperCase(Locale.ROOT), 640, 604,
                    TacticalUiKit.FONT_VIDEO_BODY, 0xCCD3E0DA);
            kit.textRight("MATCHMAKING  //  B4C TAXTIXLEMC", 1228, 36,
                    TacticalUiKit.FONT_VIDEO_BODY, 0xCCE8F3EE);
            LobbyChrome.version(kit, LobbyChrome.versionLine());
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void close() {
        this.client.setScreen(this.parent);
    }

    private void connectToMatch(ClientMatchCache.MatchTicket ticket) {
        this.connectStarted = true;
        this.cache.markConnectingToMatch();
        ClientMatchmaking.get().releaseSocket();

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return;
        }
        ServerAddress address = new ServerAddress(ticket.host(), ticket.port());
        ServerInfo info = new ServerInfo(SERVER_NAME, address.getAddress() + ":" + address.getPort(), false);
        ConnectScreen.connect(this.parent, client, address, info, false);
    }
}
