package com.tacticalmc.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.tacticalmc.ui.UiStyle;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Per-client UI preference stored at {@code config/tacticalmc-ui.json}.
 *
 * <p>This is deliberately separate from the shared server config: two players
 * connected to the same match can use different HUDs. The default is
 * {@link UiStyle#VIDEO}; {@link UiStyle#NATIVE} restores the original interface.
 */
public final class ClientUiSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "tacticalmc-ui.json";

    private static UiStyle style;
    private static boolean loaded;

    private ClientUiSettings() {
    }

    public static UiStyle style() {
        load();
        return style;
    }

    public static boolean video() {
        return style() == UiStyle.VIDEO;
    }

    public static void style(UiStyle value) {
        load();
        style = value == null ? UiStyle.VIDEO : value;
        save();
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        style = UiStyle.VIDEO;
        Path path = path();
        if (Files.notExists(path)) {
            save();
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Stored stored = GSON.fromJson(reader, Stored.class);
            style = stored == null ? UiStyle.VIDEO : UiStyle.from(stored.uiStyle);
        } catch (IOException | JsonSyntaxException ignored) {
            style = UiStyle.VIDEO;
        }
    }

    private static void save() {
        Path path = path();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                Stored stored = new Stored();
                stored.uiStyle = style.name();
                GSON.toJson(stored, writer);
            }
        } catch (IOException ignored) {
            // A read-only client keeps the in-memory choice; the game still runs.
        }
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    private static final class Stored {
        String uiStyle = UiStyle.VIDEO.name();
    }
}
