package com.tacticalmc.ui.screen;

import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * The B4C title screen.
 *
 * <p>The reference frame is a Minecraft 1.13.2 title screen with a resource
 * pack: the game's own bitmap type, big grey stone buttons, a small lower-case
 * button row under them and a quiet version line in the bottom-left corner.
 * This screen keeps that language and puts the mod in the frame: the forest
 * backdrop, the B4C shield, the wordmark, a line of splash text and three stone
 * buttons. The version line is read from the loaded mod, so it can never drift
 * from {@code gradle.properties}.
 *
 * <p>It replaces the vanilla {@link TitleScreen} by itself (see
 * {@code TacticalClient}); the vanilla screen is still the parent a player
 * returns to when a lobby closes.
 */
@Environment(EnvType.CLIENT)
public final class B4cTitleScreen extends Screen {
    private static final TacticalUiKit.Rect PLAY = new TacticalUiKit.Rect(440, 336, 400, 44);
    private static final TacticalUiKit.Rect OPTIONS = new TacticalUiKit.Rect(440, 390, 400, 44);
    private static final TacticalUiKit.Rect QUIT = new TacticalUiKit.Rect(440, 444, 400, 44);
    private static final TacticalUiKit.Rect LOBBY_LINK = new TacticalUiKit.Rect(560, 660, 74, 26);
    private static final TacticalUiKit.Rect ADMIN_LINK = new TacticalUiKit.Rect(644, 660, 74, 26);
    private static final TacticalUiKit.Rect QUIT_LINK = new TacticalUiKit.Rect(728, 660, 74, 26);

    /** The footage's splash line is a single yellow sentence; these rotate. */
    private static final String[] SPLASHES = {
            "HOSTAGE RESCUE!", "6 V 6 TACTICAL!", "FIVE MAPS!", "DEFEND THE HOSTAGE!",
            "ATTACKERS BREACH!", "BEST OF THREE!"
    };
    private static final String ADMIN = "http://127.0.0.1:25566/admin";

    private int ticks;
    private String hint = "";

    public B4cTitleScreen() {
        super(Text.literal("B4C TaxtixleMC"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0xFF05080A);
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            TacticalUiKit.Canvas canvas = kit.canvas();
            drawBackdrop(kit);
            drawBrand(kit);
            drawSplash(kit);

            drawButton(kit, canvas, PLAY, "PLAY", mouseX, mouseY, false);
            drawButton(kit, canvas, OPTIONS, "OPTIONS", mouseX, mouseY, false);
            drawButton(kit, canvas, QUIT, "QUIT GAME", mouseX, mouseY, false);

            LobbyChrome.footerButton(kit, LOBBY_LINK, "lobby", LOBBY_LINK.contains(canvas, mouseX, mouseY));
            LobbyChrome.footerButton(kit, ADMIN_LINK, "admin", ADMIN_LINK.contains(canvas, mouseX, mouseY));
            LobbyChrome.footerButton(kit, QUIT_LINK, "quit", QUIT_LINK.contains(canvas, mouseX, mouseY));

            LobbyChrome.version(kit, LobbyChrome.versionLine());
            kit.textRight(hint, 1228, 698, 1.25F, 0xFFB9E4E2);
        }
    }

    private void drawBackdrop(TacticalUiKit kit) {
        kit.image(TacticalUiKit.asset("textures/ui/loading_forest.jpg"),
                new TacticalUiKit.Rect(0, 0, TacticalUiKit.CANVAS_WIDTH, TacticalUiKit.CANVAS_HEIGHT));
        kit.gradient(new TacticalUiKit.Rect(0, 0, TacticalUiKit.CANVAS_WIDTH, TacticalUiKit.CANVAS_HEIGHT),
                0x80202B2D, 0xF0060909);
        kit.gradient(new TacticalUiKit.Rect(0, 0, TacticalUiKit.CANVAS_WIDTH, 260),
                0xC4060A0A, 0x00060A0A);
        kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, 3, 0xCCBDEBDF);
    }

    private void drawBrand(TacticalUiKit kit) {
        kit.image(TacticalUiKit.asset("textures/ui/logo.png"),
                new TacticalUiKit.Rect(592, 76, 96, 96));
        kit.textCentered("TAXTIXLE MC", 640, 186, 5.4F, TacticalUiKit.TEXT);
        kit.rule(430, 244, 420, 2, 0xCCBDEBDF);
        kit.textCentered("HOSTAGE RESCUE  //  B4C SERVER", 640, 256,
                TacticalUiKit.FONT_VIDEO_BODY, 0xFFD3DED9);
    }

    private void drawSplash(TacticalUiKit kit) {
        String splash = SPLASHES[(this.ticks / 90) % SPLASHES.length];
        float wobble = (float) Math.sin(this.ticks * 0.16D) * 0.06F + 1.0F;
        kit.textCentered(splash, 640, 290, 2.2F * wobble, 0xFFFFF04A);
    }

    private void drawButton(TacticalUiKit kit, TacticalUiKit.Canvas canvas, TacticalUiKit.Rect rect,
                            String label, int mouseX, int mouseY, boolean disabled) {
        boolean hovered = rect.contains(canvas, mouseX, mouseY);
        TacticalUiKit.ButtonState state = disabled
                ? TacticalUiKit.ButtonState.DISABLED
                : hovered ? TacticalUiKit.ButtonState.HOVERED : TacticalUiKit.ButtonState.NORMAL;
        kit.stone(rect, "", state);
        kit.textCentered(label, rect.centerX(),
                rect.centerY() - kit.textHeight(TacticalUiKit.FONT_VIDEO_TITLE) / 2.0F + 1.0F,
                TacticalUiKit.FONT_VIDEO_TITLE, disabled ? 0xFFA0A0A0 : TacticalUiKit.TEXT);
    }

    @Override
    public void tick() {
        this.ticks++;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(this.width, this.height);
        if (PLAY.contains(canvas, mouseX, mouseY) || LOBBY_LINK.contains(canvas, mouseX, mouseY)) {
            openLobby();
            return true;
        }
        if (OPTIONS.contains(canvas, mouseX, mouseY)) {
            this.client.setScreen(new OptionsScreen(this, this.client.options));
            return true;
        }
        if (ADMIN_LINK.contains(canvas, mouseX, mouseY)) {
            this.client.keyboard.setClipboard(ADMIN);
            this.hint = "ADMIN CONSOLE ADDRESS COPIED";
            return true;
        }
        if (QUIT.contains(canvas, mouseX, mouseY) || QUIT_LINK.contains(canvas, mouseX, mouseY)) {
            this.client.scheduleStop();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            openLobby();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void openLobby() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) {
            client.setScreen(new TacticalLobbyScreen(this));
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
