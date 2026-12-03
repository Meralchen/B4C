package com.tacticalmc.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.tacticalmc.TacticalMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * JSON config at {@code config/tacticalmc.json}. Loaded once from the main
 * entrypoint and lazily on first access, so a dedicated server and a client
 * read the same values.
 */
public final class ModConfigs {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "tacticalmc.json";

    private static Config config;

    private ModConfigs() {
    }

    public static Config get() {
        if (config == null) {
            load();
        }
        return config;
    }

    public static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        if (Files.notExists(path)) {
            config = new Config().normalized();
            save();
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Config loaded = GSON.fromJson(reader, Config.class);
            config = loaded == null ? new Config().normalized() : loaded.normalized();
        } catch (IOException | JsonSyntaxException e) {
            TacticalMod.LOGGER.warn("Could not read {}; using defaults", path, e);
            config = new Config().normalized();
        }
    }

    public static void save() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(get(), writer);
            }
        } catch (IOException e) {
            TacticalMod.LOGGER.warn("Could not write {}", path, e);
        }
    }

    public static final class Config {
        public static final int TEAM_SIZE = 6;
        public static final int MAX_PLAYERS = TEAM_SIZE * 2;
        /** Bounds of {@code queueTimeoutSeconds}: short enough to keep a lobby alive, long enough to fill. */
        public static final int MIN_QUEUE_TIMEOUT = 5;
        public static final int MAX_QUEUE_TIMEOUT = 600;

        /** Hostname the lobby client connects to; the coordinator binds on the server. */
        public String matchmakingHost = "127.0.0.1";
        /** Matchmaking coordinator port, taken from the 25566 spec. */
        public int matchmakingPort = 25566;
        /**
         * Shared HMAC secret for match tickets. The lobby signs every ticket
         * with it and each per-map game server verifies the same value, so a
         * server started with {@code -Db4c.matchmaking=false} can still accept
         * a handed-off ticket without running a coordinator. start-all.sh writes
         * one shared value; a lone server may leave it blank (the coordinator
         * generates and logs one).
         */
        public String matchmakingSecret = "";
        /** 12 for a real match; 1 or 2 when testing the queue alone. */
        public int minPlayersToStart = MAX_PLAYERS;
        /**
         * Seconds the oldest waiting player is held before the queue starts with
         * whoever is already there. This is what lets a small group (or one
         * player testing) actually get into a match instead of waiting forever
         * for a full 6v6.
         */
        public int queueTimeoutSeconds = 30;
        /** Address handed to clients for the match itself. */
        public String publicHost = "127.0.0.1";
        /** Port of the Minecraft server that hosts the match. */
        public int gamePort = 25565;
        /** Registry ids of the CGM fork items, resolved through the item registry. */
        public CgmItems cgm = new CgmItems();
        /** Where maps and music are published: the GitHub content folders. */
        public Content content = new Content();

        public Config normalized() {
            if (matchmakingHost == null || matchmakingHost.isBlank()) {
                matchmakingHost = "127.0.0.1";
            }
            matchmakingPort = Math.max(1, Math.min(65535, matchmakingPort));
            matchmakingSecret = matchmakingSecret == null ? "" : matchmakingSecret.trim();
            minPlayersToStart = Math.max(1, Math.min(MAX_PLAYERS, minPlayersToStart));
            queueTimeoutSeconds = Math.max(MIN_QUEUE_TIMEOUT, Math.min(MAX_QUEUE_TIMEOUT, queueTimeoutSeconds));
            if (publicHost == null || publicHost.isBlank()) {
                publicHost = "127.0.0.1";
            }
            gamePort = Math.max(1, Math.min(65535, gamePort));
            cgm = cgm == null ? new CgmItems() : cgm.normalized();
            content = content == null ? new Content() : content.normalized();
            return this;
        }
    }

    /**
     * The GitHub content repository both sides read: maps for the server, music
     * for the client. The repository has to be public, because the sync carries no
     * token; {@code enabled=false} turns every sync off.
     */
    public static final class Content {
        public boolean enabled = true;
        public String owner = "Meralchen";
        public String repo = "B4C";
        public String ref = "main";
        /** Folder holding the .ogg tracks the client plays. */
        public String musicPath = "music";
        /** Folder holding the map archives and arena definitions the server syncs. */
        public String mapsPath = "maps";
        /** Sync the maps once, in the background, when a dedicated server starts. */
        public boolean syncMapsOnStart = true;

        public Content normalized() {
            if (owner == null || owner.isBlank()) {
                owner = "Meralchen";
            }
            if (repo == null || repo.isBlank()) {
                repo = "B4C";
            }
            if (ref == null || ref.isBlank()) {
                ref = "main";
            }
            if (musicPath == null || musicPath.isBlank()) {
                musicPath = "music";
            }
            if (mapsPath == null || mapsPath.isBlank()) {
                mapsPath = "maps";
            }
            musicPath = trimSlashes(musicPath);
            mapsPath = trimSlashes(mapsPath);
            return this;
        }

        private static String trimSlashes(String path) {
            return path.replace('\\', '/').replaceAll("^/+|/+$", "");
        }
    }

    /**
     * Item registry ids shipped by the CGM 1.20.1 fork (1.4.20). Nothing here is
     * compiled against: {@code CgmWeaponBridge} looks each one up with
     * {@code Registries.ITEM.get(new Identifier(id))} and skips what is missing.
     */
    public static final class CgmItems {
        public String pistol = "cgm:pistol";
        public String machinePistol = "cgm:machine_pistol";
        public String rifle = "cgm:rifle";
        public String assaultRifle = "cgm:assault_rifle";
        public String shotgun = "cgm:shotgun";
        public String sniperRifle = "cgm:sniper_rifle";
        public String heavyRifle = "cgm:heavy_rifle";
        public String grenadeLauncher = "cgm:grenade_launcher";
        public String bazooka = "cgm:bazooka";
        public String miniGun = "cgm:mini_gun";

        public String basicBullet = "cgm:basic_bullet";
        public String advancedBullet = "cgm:advanced_bullet";
        public String shell = "cgm:shell";
        public String missile = "cgm:missile";

        public String grenade = "cgm:grenade";
        public String stunGrenade = "cgm:stun_grenade";

        public String shortScope = "cgm:short_scope";
        public String mediumScope = "cgm:medium_scope";
        public String longScope = "cgm:long_scope";
        public String silencer = "cgm:silencer";
        public String lightGrip = "cgm:light_grip";
        public String specialisedGrip = "cgm:specialised_grip";

        /**
         * A hand-edited config may set a key to null or blank; restore the CGM
         * 1.4.20 default so the bridge never builds an Identifier from null.
         */
        public CgmItems normalized() {
            pistol = orDefault(pistol, "cgm:pistol");
            machinePistol = orDefault(machinePistol, "cgm:machine_pistol");
            rifle = orDefault(rifle, "cgm:rifle");
            assaultRifle = orDefault(assaultRifle, "cgm:assault_rifle");
            shotgun = orDefault(shotgun, "cgm:shotgun");
            sniperRifle = orDefault(sniperRifle, "cgm:sniper_rifle");
            heavyRifle = orDefault(heavyRifle, "cgm:heavy_rifle");
            grenadeLauncher = orDefault(grenadeLauncher, "cgm:grenade_launcher");
            bazooka = orDefault(bazooka, "cgm:bazooka");
            miniGun = orDefault(miniGun, "cgm:mini_gun");
            basicBullet = orDefault(basicBullet, "cgm:basic_bullet");
            advancedBullet = orDefault(advancedBullet, "cgm:advanced_bullet");
            shell = orDefault(shell, "cgm:shell");
            missile = orDefault(missile, "cgm:missile");
            grenade = orDefault(grenade, "cgm:grenade");
            stunGrenade = orDefault(stunGrenade, "cgm:stun_grenade");
            shortScope = orDefault(shortScope, "cgm:short_scope");
            mediumScope = orDefault(mediumScope, "cgm:medium_scope");
            longScope = orDefault(longScope, "cgm:long_scope");
            silencer = orDefault(silencer, "cgm:silencer");
            lightGrip = orDefault(lightGrip, "cgm:light_grip");
            specialisedGrip = orDefault(specialisedGrip, "cgm:specialised_grip");
            return this;
        }

        private static String orDefault(String value, String fallback) {
            return value == null || value.isBlank() ? fallback : value;
        }
    }
}
