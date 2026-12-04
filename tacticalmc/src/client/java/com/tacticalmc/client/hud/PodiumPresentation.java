package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;

/**
 * The one owner of the client's celebration presentation state. It borrows the
 * player's perspective for the podium orbit, keeps it for the whole phase, and
 * always gives it back on phase exit or connection change. No other class
 * writes the podium perspective.
 */
@Environment(EnvType.CLIENT)
public final class PodiumPresentation {
    private static Perspective borrowed;

    public static void tick(MinecraftClient client) {
        if (client == null) {
            return;
        }
        if ("MAP_INTRO".equals(ClientGameState.phase()) && client.inGameHud != null) {
            // Voice-chat and other mods print connection warnings into chat at
            // join time; the briefing card must be clean, not a chat log.
            client.inGameHud.getChatHud().clear(true);
        }
        if ("CELEBRATION".equals(ClientGameState.phase())) {
            if (borrowed == null) {
                borrowed = client.options.getPerspective();
                client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            }
        } else {
            restore(client);
        }
    }

    /** Returns the user's perspective and clears the borrowed state. */
    public static void restore(MinecraftClient client) {
        if (borrowed == null) {
            return;
        }
        if (client != null) {
            client.options.setPerspective(borrowed);
        }
        borrowed = null;
    }

    private PodiumPresentation() {
    }
}
