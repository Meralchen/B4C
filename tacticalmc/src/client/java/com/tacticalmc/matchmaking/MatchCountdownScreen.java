package com.tacticalmc.matchmaking;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.util.math.MatrixStack;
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
    private static final int CARD_WIDTH = 300;
    private static final int CARD_HEIGHT = 132;
    private static final int BACKDROP = 0xF00B0E12;
    private static final int CARD = 0xF0161C24;
    private static final int ACCENT = 0xFF37A6FF;
    private static final int TRACK = 0xFF243040;
    private static final int MUTED = 0xFF9AA6B2;
    private static final int WHITE = 0xFFFFFFFF;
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
        context.fill(0, 0, this.width, this.height, BACKDROP);
        if (ticket == null) {
            return;
        }

        int cardX = (this.width - CARD_WIDTH) / 2;
        int cardY = (this.height - CARD_HEIGHT) / 2;
        context.fill(cardX - 1, cardY - 1, cardX + CARD_WIDTH + 1, cardY + CARD_HEIGHT + 1, ACCENT);
        context.fill(cardX, cardY, cardX + CARD_WIDTH, cardY + CARD_HEIGHT, CARD);
        context.fill(cardX, cardY, cardX + CARD_WIDTH, cardY + 3, ACCENT);

        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("MATCH FOUND"), this.width / 2, cardY + 14, WHITE);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal(ticket.mapId().toUpperCase(Locale.ROOT) + "  //  " + ticket.team()),
                this.width / 2, cardY + 30, ACCENT);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal(ticket.players().size() + " PLAYERS  //  " + ticket.addressLabel()),
                this.width / 2, cardY + 44, MUTED);

        int seconds = Math.max(1, this.cache.remainingCountdownSeconds());
        MatrixStack matrices = context.getMatrices();
        matrices.push();
        matrices.translate(this.width / 2.0, cardY + 62.0, 0.0);
        matrices.scale(3.0F, 3.0F, 1.0F);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal(Integer.toString(seconds)), 0, 0, WHITE);
        matrices.pop();

        int barX = cardX + 20;
        int barY = cardY + CARD_HEIGHT - 20;
        int barWidth = CARD_WIDTH - 40;
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Joining " + ticket.addressLabel()), this.width / 2, barY - 14, MUTED);
        context.fill(barX, barY, barX + barWidth, barY + 4, TRACK);
        int filled = (int) Math.round(barWidth * this.cache.countdownProgress());
        if (filled > 0) {
            context.fill(barX, barY, barX + filled, barY + 4, ACCENT);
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
