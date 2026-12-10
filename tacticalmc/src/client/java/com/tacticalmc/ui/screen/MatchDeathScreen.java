package com.tacticalmc.ui.screen;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * The screen a dead player sits on inside a B4C match.
 *
 * <p>Clearing the screen does not work: the vanilla client puts the death
 * screen back every tick while the player is dead. A screen of our own keeps
 * that from happening, pauses nothing, draws nothing, and lets the killcam and
 * the result card own the frame. {@code TacticalClient} closes it when the
 * match moves on, and {@code VideoHud} and {@code CinematicOverlay} draw over
 * it like they do over no screen at all.
 */
public final class MatchDeathScreen extends Screen {
    public MatchDeathScreen() {
        super(Text.empty());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // The killcam, the round card and the HUD paint the frame.
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void close() {
        // Closed by the match phase, not by the player.
    }
}
