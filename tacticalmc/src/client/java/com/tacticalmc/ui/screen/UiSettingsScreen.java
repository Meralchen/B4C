package com.tacticalmc.ui.screen;

import com.tacticalmc.client.ClientUiSettings;
import com.tacticalmc.ui.TacticalUiKit;
import com.tacticalmc.ui.UiStyle;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Settings for the client presentation. Two cards are offered: the video-style
 * tactical UI (default) and the original native B4C UI. The choice is stored by
 * {@link ClientUiSettings} and applied immediately to every screen and overlay.
 *
 * <p>Opened from the multiplayer lobby's Options button or the {@code F7}
 * keybind, so it is reachable before a match and without a config file edit.
 */
@Environment(EnvType.CLIENT)
public final class UiSettingsScreen extends Screen {
    private static final int CARD_Y = 208;
    private static final int CARD_WIDTH = 474;
    private static final int CARD_HEIGHT = 300;
    private static final int VIDEO_X = 132;
    private static final int NATIVE_X = 674;
    private static final int BACK_Y = 626;
    private static final int BACK_WIDTH = 170;
    private static final int BACK_HEIGHT = 42;

    private static final TacticalUiKit.Rect VIDEO_CARD =
            new TacticalUiKit.Rect(VIDEO_X, CARD_Y, CARD_WIDTH, CARD_HEIGHT);
    private static final TacticalUiKit.Rect NATIVE_CARD =
            new TacticalUiKit.Rect(NATIVE_X, CARD_Y, CARD_WIDTH, CARD_HEIGHT);
    private static final TacticalUiKit.Rect BACK =
            new TacticalUiKit.Rect(78, BACK_Y, BACK_WIDTH, BACK_HEIGHT);

    private final Screen parent;

    public UiSettingsScreen(Screen parent) {
        super(Text.literal("B4C UI settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        // Every control is drawn by the kit.
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        UiStyle selected = ClientUiSettings.style();
        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(this.width, this.height);
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            kit.dim(0xEE080B0D);
            kit.context().fillGradient(0, 0, TacticalUiKit.CANVAS_WIDTH, TacticalUiKit.CANVAS_HEIGHT,
                    0xAA10191A, 0xF006090B);
            kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, 4, TacticalUiKit.ACCENT);

            kit.text("SETTINGS", 64, 34, TacticalUiKit.FONT_VIDEO_DISPLAY, TacticalUiKit.TEXT);
            kit.text("INTERFACE", 66, 94, TacticalUiKit.FONT_VIDEO_SECTION, TacticalUiKit.TEXT_MUTED);
            kit.textRight("B4C TAXTIXLEMC  //  CLIENT", 1216, 42,
                    TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
            kit.rule(64, 126, 1152, 2, 0x662FA8FF);

            kit.text("CHOOSE HOW THE GAME LOOKS", 64, 150, TacticalUiKit.FONT_VIDEO_TITLE,
                    TacticalUiKit.TEXT);
            kit.text("The server and matchmaking are unchanged. This only affects your screen.",
                    64, 178, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_MUTED);

            drawCard(kit, VIDEO_CARD, UiStyle.VIDEO, selected == UiStyle.VIDEO, canvas, mouseX, mouseY);
            drawCard(kit, NATIVE_CARD, UiStyle.NATIVE, selected == UiStyle.NATIVE, canvas, mouseX, mouseY);

            kit.text("F7 OPENS THIS SCREEN IN-GAME  //  ESC RETURNS", 64, 684,
                    TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
            kit.button(BACK, "BACK", BACK.contains(canvas, mouseX, mouseY)
                    ? TacticalUiKit.ButtonState.HOVERED : TacticalUiKit.ButtonState.NORMAL,
                    TacticalUiKit.TEXT_MUTED);
        }
    }

    private void drawCard(TacticalUiKit kit, TacticalUiKit.Rect rect, UiStyle style, boolean selected,
                          TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        boolean hovered = rect.contains(canvas, mouseX, mouseY);
        int border = selected ? TacticalUiKit.ACCENT
                : hovered ? TacticalUiKit.TEXT_MUTED : TacticalUiKit.BORDER;
        int fill = selected ? 0xF01A2A34 : hovered ? 0xF0182026 : 0xE012171B;
        kit.panel(rect, fill, border, selected ? TacticalUiKit.ACCENT : 0);
        kit.cornerTicks(rect, 16, selected ? TacticalUiKit.ACCENT : 0x503EA6FF);

        kit.text(style.label(), rect.x() + 28, rect.y() + 26, TacticalUiKit.FONT_VIDEO_DISPLAY,
                selected ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_MUTED);
        kit.text(style.tagline(), rect.x() + 30, rect.y() + 84, TacticalUiKit.FONT_VIDEO_SECTION,
                selected ? TacticalUiKit.ACCENT : TacticalUiKit.TEXT_DIM);
        kit.rule(rect.x() + 28, rect.y() + 112, rect.width() - 56, 2,
                selected ? TacticalUiKit.ACCENT : TacticalUiKit.BORDER);

        if (style == UiStyle.VIDEO) {
            drawVideoPreview(kit, rect.x() + 28, rect.y() + 132, rect.width() - 56);
        } else {
            drawNativePreview(kit, rect.x() + 28, rect.y() + 132, rect.width() - 56);
        }

        kit.text(style.description(), rect.x() + 28, rect.y() + CARD_HEIGHT - 50,
                TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_MUTED);
        kit.text(selected ? "SELECTED" : "CLICK TO USE", rect.x() + 28,
                rect.y() + CARD_HEIGHT - 26, TacticalUiKit.FONT_VIDEO_BODY,
                selected ? TacticalUiKit.SUCCESS : TacticalUiKit.TEXT_DIM);
        if (selected) {
            kit.rule(rect.x(), rect.bottom() - 4, rect.width(), 4, TacticalUiKit.ACCENT);
        }
    }

    private void drawVideoPreview(TacticalUiKit kit, float x, float y, float width) {
        kit.rule(x, y, width, 96, 0xFF121A1D);
        kit.rule(x, y, width, 28, 0xCC24383C);
        for (int index = 0; index < 6; index++) {
            kit.rule(x + 8 + index * 19, y + 5, 16, 16, index == 5 ? 0xFF3EA6FF : 0xFF45565A);
        }
        kit.rule(x + width - 90, y + 7, 34, 12, 0xFFCFE7E6);
        kit.rule(x + width - 24, y + 7, 16, 12, 0xFFCFE7E6);
        kit.rule(x + 14, y + 48, 92, 4, 0xFFEEF5F2);
        kit.rule(x + 14, y + 57, 150, 3, 0x99EEF5F2);
        kit.rule(x + width - 96, y + 48, 82, 3, 0x99EEF5F2);
        kit.text("TOP HEADS  //  TAB BOARD  //  FULL-SCREEN MENUS", x + 14, y + 74,
                TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
    }

    private void drawNativePreview(TacticalUiKit kit, float x, float y, float width) {
        kit.rule(x, y, width, 96, 0xFF121A22);
        kit.panel(new TacticalUiKit.Rect(x + 8, y + 8, width - 16, 80), 0xFF181B1F,
                TacticalUiKit.BORDER, TacticalUiKit.ACCENT);
        kit.rule(x + 22, y + 24, 110, 5, 0xFFEEF5F2);
        kit.rule(x + 22, y + 38, 170, 3, 0xFF8E9AA5);
        kit.rule(x + width - 80, y + 22, 14, 14, 0xFF3EA6FF);
        kit.rule(x + width - 60, y + 22, 14, 14, 0xFFE04B4B);
        kit.text("PANELS  //  BLUE ACCENT  //  CLASSIC B4C", x + 14, y + 74,
                TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.TEXT_DIM);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(this.width, this.height);
        if (VIDEO_CARD.contains(canvas, mouseX, mouseY)) {
            ClientUiSettings.style(UiStyle.VIDEO);
            return true;
        }
        if (NATIVE_CARD.contains(canvas, mouseX, mouseY)) {
            ClientUiSettings.style(UiStyle.NATIVE);
            return true;
        }
        if (BACK.contains(canvas, mouseX, mouseY)) {
            close();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
