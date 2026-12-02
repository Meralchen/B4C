package com.tacticalmc.matchmaking;

import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;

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
        ClientMatchCache.MatchTicket ticket = this.cache.ticket();
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            kit.dim(BACKDROP);
            if (ticket == null) {
                return;
            }

            kit.logo(48, 30, 44);
            kit.text("B4C TAXTIXLEMC", 102, 40, TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
            kit.textRight("MATCHMAKING  //  CONNECTING", 1232, 40,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            kit.rule(48, 86, 1184, 2, TacticalUiKit.ACCENT);

            kit.textCentered("MATCH FOUND", 640, 166, TacticalUiKit.FONT_DISPLAY, TacticalUiKit.TEXT);
            kit.rule(470, 224, 340, 3, TacticalUiKit.ACCENT);
            kit.textCentered(ticket.mapId().toUpperCase(Locale.ROOT), 640, 240,
                    TacticalUiKit.FONT_TITLE, TacticalUiKit.TEXT);
            kit.textCentered(ticket.team() + "  //  " + ticket.players().size() + " PLAYERS", 640,
                    272, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);

            int seconds = Math.max(1, this.cache.remainingCountdownSeconds());
            kit.textCentered(Integer.toString(seconds), 640, 318, 7.0F, TacticalUiKit.TEXT);
            kit.textCentered("JOINING " + ticket.addressLabel(), 640, 426,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            kit.bar(new TacticalUiKit.Rect(400, 456, 480, 8),
                    (float) this.cache.countdownProgress());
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
