package com.tacticalmc.ui.screen;

import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The shared menu chrome: the reference footage's MULTIPLAYER header, its tab
 * row and the stone button stack that every front end (title screen, lobby and
 * the MATCH FOUND countdown) is built from.
 *
 * <p>It is one class, not three copies, so the lobby under the countdown is the
 * same menu the player just left, and the title screen speaks the same
 * language: bright white pixel type on a darkened frame, grey stone buttons,
 * a thin cyan accent and a quiet lowercase footer.
 */
@Environment(EnvType.CLIENT)
public final class LobbyChrome {
    /** Design-canvas geometry, shared by the lobby and the countdown overlay. */
    public static final TacticalUiKit.Rect TAB_PLAY = new TacticalUiKit.Rect(52, 84, 172, 46);
    public static final TacticalUiKit.Rect TAB_MAPS = new TacticalUiKit.Rect(230, 84, 172, 46);
    public static final TacticalUiKit.Rect TAB_SERVER = new TacticalUiKit.Rect(408, 84, 172, 46);
    public static final TacticalUiKit.Rect TAB_HELP = new TacticalUiKit.Rect(586, 84, 172, 46);

    public static final TacticalUiKit.Rect STACK_ONE = new TacticalUiKit.Rect(52, 190, 330, 54);
    public static final TacticalUiKit.Rect STACK_TWO = new TacticalUiKit.Rect(52, 254, 330, 54);
    public static final TacticalUiKit.Rect STACK_THREE = new TacticalUiKit.Rect(52, 318, 330, 54);
    public static final TacticalUiKit.Rect STACK_FOUR = new TacticalUiKit.Rect(52, 382, 330, 54);
    public static final TacticalUiKit.Rect STACK_FIVE = new TacticalUiKit.Rect(52, 446, 330, 54);

    public static final TacticalUiKit.Rect SIDE_PANEL = new TacticalUiKit.Rect(886, 158, 342, 330);
    public static final TacticalUiKit.Rect MAP_CARD = new TacticalUiKit.Rect(886, 502, 342, 160);
    public static final TacticalUiKit.Rect BACK = new TacticalUiKit.Rect(52, 660, 118, 30);
    public static final TacticalUiKit.Rect OPTIONS = new TacticalUiKit.Rect(180, 660, 118, 30);
    public static final TacticalUiKit.Rect[] TABS = {TAB_PLAY, TAB_MAPS, TAB_SERVER, TAB_HELP};
    public static final String[] TAB_LABELS = {"PLAY", "WEAPONS", "CAREER", "STORE"};
    public static final TacticalUiKit.Rect[] STACK_RECTS = {
            STACK_ONE, STACK_TWO, STACK_THREE, STACK_FOUR, STACK_FIVE
    };
    public static final String[] STACK_LABELS = {
            "Quick Match", "Hostage Rescue", "Deployment Map", "Loadout", "Options"
    };

    private LobbyChrome() {
    }

    /** The darkened map frame behind every menu. */
    public static void background(TacticalUiKit kit) {
        kit.image(TacticalUiKit.asset("textures/ui/lobby_operator.jpg"),
                new TacticalUiKit.Rect(0, 0, TacticalUiKit.CANVAS_WIDTH, TacticalUiKit.CANVAS_HEIGHT));
        kit.gradient(new TacticalUiKit.Rect(0, 0, TacticalUiKit.CANVAS_WIDTH, TacticalUiKit.CANVAS_HEIGHT),
                0x8A0A0F10, 0xE6070A0A);
        // The footage's header band: the title and tabs sit on a darker strip
        // that fades out above the button column.
        kit.gradient(new TacticalUiKit.Rect(0, 0, TacticalUiKit.CANVAS_WIDTH, 176),
                0xD90A0E0F, 0x000A0E0F);
        kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, 3, 0xCCBDEBDF);
    }

    /** A soft drop shadow under a panel, drawn before the panel itself. */
    public static void panelShadow(TacticalUiKit kit, TacticalUiKit.Rect rect) {
        kit.rule(rect.x() + 4, rect.y() + 4, rect.width(), rect.height(), 0x66000000);
    }

    /** The oversized MULTIPLAYER wordmark, top left, like the footage. */
    public static void title(TacticalUiKit kit) {
        kit.text("MULTIPLAYER", 52, 16, 5.2F, TacticalUiKit.TEXT);
        kit.text("B4C  //  HOSTAGE RESCUE", 54, 72, TacticalUiKit.FONT_VIDEO_BODY,
                TacticalUiKit.TEXT_MUTED);
    }

    /** One tab; the active one is a raised stone plate with a cyan underline. */
    public static void tab(TacticalUiKit kit, TacticalUiKit.Rect rect, String label, boolean active) {
        if (active) {
            kit.stoneSelected(rect, label);
        } else {
            kit.text(label, rect.x() + 14.0F, rect.centerY() - kit.textHeight(TacticalUiKit.FONT_VIDEO_TITLE) / 2.0F,
                    TacticalUiKit.FONT_VIDEO_TITLE, 0xFFD3D9D6);
        }
    }

    /** The five-button stone stack the footage puts under the tabs. */
    public static void stack(TacticalUiKit kit, TacticalUiKit.Rect[] rects, String[] labels,
                             int activeIndex) {
        for (int index = 0; index < rects.length; index++) {
            if (index == activeIndex) {
                kit.stoneSelected(rects[index], labels[index]);
            } else {
                kit.stone(rects[index], labels[index], TacticalUiKit.ButtonState.NORMAL);
            }
        }
    }

    /** The little footer buttons, written in lower case like the title screen. */
    public static void footerButton(TacticalUiKit kit, TacticalUiKit.Rect rect, String label,
                                    boolean hovered) {
        kit.rule(rect.x(), rect.y(), rect.width(), rect.height(), hovered ? 0xD02B3334 : 0xC81A2021);
        kit.rule(rect.x(), rect.y(), rect.width(), 1, hovered ? 0x99FFFFFF : 0x44FFFFFF);
        kit.rule(rect.x(), rect.bottom() - 1, rect.width(), 1, hovered ? 0x99FFFFFF : 0x44FFFFFF);
        kit.rule(rect.x(), rect.y(), 1, rect.height(), hovered ? 0x99FFFFFF : 0x44FFFFFF);
        kit.rule(rect.right() - 1, rect.y(), 1, rect.height(), hovered ? 0x99FFFFFF : 0x44FFFFFF);
        kit.textCentered(label, rect.centerX(),
                rect.centerY() - kit.textHeight(TacticalUiKit.FONT_VIDEO_BODY) / 2.0F,
                TacticalUiKit.FONT_VIDEO_BODY, hovered ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_MUTED);
    }

    /** Version line, bottom left, as on the reference title screen. */
    public static void version(TacticalUiKit kit, String text) {
        kit.text(text, 52, 698, 1.25F, 0xFF9AA4A1);
    }

    /** The footer line, read from the loaded mod so it cannot drift from the jar. */
    public static String versionLine() {
        String version = FabricLoader.getInstance().getModContainer("tacticalmc")
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("0.17.0");
        return "B4C TaxtixleMC v" + version + "  //  Minecraft 1.20.1  //  Fabric";
    }
}
