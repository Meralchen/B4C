#!/usr/bin/env python3
"""Build the downloadable B4C TaxtixleMC packs.

Two client flavours and one prebuilt server, all offline: every jar comes from
this repository, and the server carries the map archives so a fresh install
never needs GitHub.

  b4c-taxtixlemc-<v>-client.zip            minimal client: the mod and the four jars
                                       it needs (Fabric API, CGM, Framework,
                                       Forge Config API Port)
  b4c-taxtixlemc-<v>-client-optimized.zip  the same plus every mod from the original
                                       FPS Craft client pack - Sodium, Iris,
                                       voice chat, ragdolls, Better Combat and
                                       the rest, 36 jars in all
  b4c-taxtixlemc-<v>-server.zip            prebuilt dedicated server: launcher, the
                                       mod, every shared client/server mod, every
                                       map from maps/, tuned server.properties
                                       and launch scripts
  SHA256SUMS.txt                       checksums of the jar and all three packs

Usage:
  python3 tacticalmc/tools/build_packs.py [--version 1.0.0] [--jar PATH] [--out DIR]

Archives are byte-reproducible: every entry gets the same timestamp, so the same
inputs produce the same zip.
"""
import argparse
import hashlib
import json
import os
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
MODS = os.path.join(ROOT, "modpack", "mods")
MAPS = os.path.join(ROOT, "maps")
TEMPLATES = os.path.join(ROOT, "modpack", "templates")
SERVER_LAUNCHER = os.path.join(ROOT, "server", "fabric-server-launch.jar")
ZIP_DATE = (2026, 1, 1, 0, 0, 0)
MC = "1.20.1"
LOADER = "0.16.14"

# The mod needs these four besides itself; Framework and Forge Config API Port
# are what CGM 1.4.20 declares.
REQUIRED = [
    ("fabric-api-", "Fabric API, required by the mod and by CGM"),
    ("cgm-", "MrCrayfish's Gun Mod, the weapon items and models"),
    ("framework-", "Framework, CGM's config and registration library"),
    ("forgeconfigapiport-", "Forge Config API Port, required by Framework"),
]

MAP_EXTENSIONS = (".zip", ".rar")
# Every server download starts on chalet with all five worlds already unpacked.
PREINSTALLED_MAPS = (
    ("chalet", "Chalet.zip"),
    ("frutiger-aero-mall-1-1", "FRUTIGER AERO MALL 1.1.zip"),
    ("frutiger-aero-spawn", "frutiger-aero-spawn.zip"),
    ("gta-5-galaxy-super-yacht", "gta-5-galaxy-super-yacht.zip"),
    ("rus", "rus.zip"),
)
ARENAS = os.path.join(MAPS, "arenas")
SHARED_FEATURES = ("Fabric API, MrCrayfish's Gun Mod, Framework, Forge Config API "
                   "Port, Noisium, ragdolls,\n"
                   "                             voice chat, Better Combat, "
                   "Player Animator, Emotecraft,\n"
                   "                             Sound Physics, Entity Culling, "
                   "FerriteCore, Lithium, Krypton")


def fail(message):
    raise SystemExit("error: " + message)


def jar_files():
    return sorted(
        os.path.join(MODS, name) for name in os.listdir(MODS) if name.endswith(".jar")
    )


def pick(prefix):
    candidates = sorted(
        name for name in os.listdir(MODS)
        if name.startswith(prefix) and name.endswith(".jar")
    )
    if not candidates:
        fail("no %s*.jar in %s" % (prefix, os.path.relpath(MODS, ROOT)))
    return os.path.join(MODS, candidates[-1])


def mod_environment(path):
    """The fabric.mod.json `environment` of a jar: client, server or *."""
    try:
        with zipfile.ZipFile(path) as archive:
            data = json.loads(archive.read("fabric.mod.json").decode("utf-8-sig"))
    except (KeyError, ValueError, zipfile.BadZipFile) as error:
        fail("cannot read fabric.mod.json from %s: %s" % (path, error))
    environment = data.get("environment", "*")
    return environment if environment in ("client", "server") else "*"


def read(path):
    with open(path, encoding="utf-8") as handle:
        return handle.read()


def launcher_script(name):
    """A launcher script as the exact bytes the zip stores.

    Read as bytes, not text: opening start.bat as text translates its CRLF
    endings to LF, and cmd.exe mis-parses LF-only batch files, which shipped in
    1.0.24/1.0.25 as garbled "Der Befehl ..." errors and an empty -Xms. The
    scripts must stay plain ASCII for the same reason.
    """
    with open(os.path.join(TEMPLATES, name), "rb") as handle:
        data = handle.read()
    data = data.replace(b"__MC__", MC.encode()).replace(b"__LOADER__", LOADER.encode())
    data = data.replace(b"FPS Craft", b"B4C TaxtixleMC")
    try:
        data.decode("ascii")
    except UnicodeDecodeError:
        fail("%s must be plain ASCII: cmd.exe mis-parses UTF-8 in launcher scripts" % name)
    if name.endswith(".bat") and data.replace(b"\r\n", b"").count(b"\n"):
        fail("%s must use CRLF line endings: cmd.exe mis-parses LF-only batch files" % name)
    return data


def write_zip(path, entries, executable=()):
    """entries: [(name in zip, bytes)]. Fixed timestamps keep it reproducible."""
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for name, payload in entries:
            info = zipfile.ZipInfo(name, ZIP_DATE)
            info.compress_type = zipfile.ZIP_DEFLATED
            mode = 0o755 if name in executable else 0o644
            info.external_attr = (0o100000 | mode) << 16
            archive.writestr(info, payload)


def sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as handle:
        for chunk in iter(lambda: handle.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def instance_entries(label, readme, jars):
    """instance.cfg + mmc-pack.json + README + the jars, for Prism/MultiMC."""
    instance = (
        "InstanceType=OneSix\n"
        "name=%s\n"
        "iconKey=default\n"
        "notes=%s\n"
    ) % (label, label)
    pack = {
        "formatVersion": 1,
        "name": label,
        "components": [
            {"uid": "net.minecraft", "version": MC, "important": True},
            {"uid": "net.fabricmc.fabric-loader", "version": LOADER},
        ],
    }
    entries = [
        ("instance.cfg", instance.encode()),
        ("mmc-pack.json", (json.dumps(pack, indent=2) + "\n").encode()),
        (".minecraft/README-b4c-taxtixlemc.txt", readme.encode()),
    ]
    for jar in jars:
        with open(jar, "rb") as handle:
            entries.append((".minecraft/mods/" + os.path.basename(jar), handle.read()))
    return entries


CLIENT_INTRO = (
    "Import this zip: Prism Launcher -> Add Instance -> Import from zip\n"
    "(MultiMC: Add Instance -> Import from zip). Then sign in and start.\n"
    "Java 17 or newer is required (Prism: Settings -> Java; 21 recommended);\n"
    "the launcher downloads Minecraft 1.20.1 and Fabric Loader itself.\n\n"
)
CLIENT_OUTRO = (
    "\nFirst join: the client syncs the music folder from GitHub into\n"
    "resourcepacks/B4C-TaxtixleMC-Music.zip and plays it in the background.\n"
    "Interface: hold Tab for the scoreboard and team board; R reloads.\n"
)


def client_listing(jars):
    return "\n".join("  .minecraft/mods/%s" % os.path.basename(jar) for jar in jars)


def minimal_client_entries(jars, version):
    readme = (
        "B4C TaxtixleMC %s - client instance\n"
        "================================\n\n" % version
        + CLIENT_INTRO
        + "This is the minimal pack: the gamemode and exactly what it needs.\n"
        "b4c-taxtixlemc-%s-client-optimized.zip adds the full FPS Craft client mod\n"
        "set on top.\n\nContents\n%s\n" % (version, client_listing(jars))
        + CLIENT_OUTRO
        + "The server runs the match; join the server the operator gives you.\n"
    )
    return instance_entries("B4C TaxtixleMC %s" % version, readme, jars)


def optimized_client_entries(jars, version):
    readme = (
        "B4C TaxtixleMC %s - optimized client instance\n"
        "==========================================\n\n" % version
        + CLIENT_INTRO
        + "This is the full pack: B4C TaxtixleMC plus every mod from the original\n"
        "FPS Craft client, so the performance and visual mods the game was\n"
        "tuned around are all present.\n\n"
        "If you want only what B4C TaxtixleMC needs, import\n"
        "b4c-taxtixlemc-%s-client.zip instead.\n\nContents (%d jars)\n%s\n"
        % (version, len(jars), client_listing(jars))
        + "\nSome of these change how the game feels: Better Combat alters melee,\n"
        "Player Animator and the ragdoll mod animate deaths, and Simple Voice\n"
        "Chat needs the server to run its mod (the B4C TaxtixleMC server pack does).\n"
        "Remove a jar from mods/ if you would rather not have it.\n"
        + CLIENT_OUTRO
    )
    return instance_entries("B4C TaxtixleMC %s (optimized)" % version, readme, jars)


def map_files():
    if not os.path.isdir(MAPS):
        return []
    return sorted(
        os.path.join(MAPS, name) for name in os.listdir(MAPS)
        if name.lower().endswith(MAP_EXTENSIONS) and not name.startswith(".")
    )


def server_entries(jars, version):
    properties = read(os.path.join(TEMPLATES, "server.properties"))
    properties = properties.replace("motd=FPS Craft - 6v6 Hostage Rescue",
                                    "motd=B4C TaxtixleMC - 6v6 Hostage Rescue")
    # The pack ships every world; start on chalet by default.
    properties = properties.replace("level-name=world", "level-name=chalet")
    start_sh = launcher_script("start.sh")
    start_bat = launcher_script("start.bat")

    maps = map_files()
    world_entries = []
    arena_entries = []
    for map_id, archive in PREINSTALLED_MAPS:
        world = os.path.join(MAPS, "extracted", map_id)
        if not os.path.isfile(os.path.join(world, "level.dat")):
            fail("preinstalled map %s has no extracted level.dat" % map_id)
        for root, dirs, files in os.walk(world):
            dirs.sort()
            for name in sorted(files):
                full = os.path.join(root, name)
                rel = os.path.relpath(full, world).replace(os.sep, "/")
                with open(full, "rb") as handle:
                    world_entries.append((map_id + "/" + rel, handle.read()))
        arena = os.path.join(ARENAS, map_id + ".json")
        if not os.path.isfile(arena):
            fail("preinstalled map %s has no ready arena at %s" % (map_id, arena))
        with open(arena, "rb") as handle:
            arena_entries.append(("config/tacticalmc/arenas/" + map_id + ".json", handle.read()))
        if not os.path.isfile(os.path.join(MAPS, archive)):
            fail("preinstalled map %s has no archive %s" % (map_id, archive))
    map_lines = ["  %s/%s" % (map_id, archive) for map_id, archive in PREINSTALLED_MAPS]
    install_lines = ["  %s - world and ready arena already installed" % map_id
                     for map_id, _ in PREINSTALLED_MAPS]
    readme = (
        "B4C TaxtixleMC %s - dedicated server\n"
        "=================================\n\n"
        "Prebuilt: Fabric %s for Minecraft %s with every jar it needs, and the\n"
        "launcher that downloads Minecraft itself on the first start.\n\n"
        "Contents\n"
        "  fabric-server-launch.jar   Fabric %s launcher\n"
        "  mods/                      B4C TaxtixleMC and %d shared client/server mods\n"
        "                             (%s)\n"
        "  <map>/                     all five worlds, already unpacked\n"
        "  config/tacticalmc/arenas/  ready arenas with spawns, border and intro\n"
        "  mods/B4C/maps/             the five source archives for new maps\n"
        "  config/tacticalmc/content/maps/   the same archives for the sync\n"
        "  server.properties          default level-name=chalet\n"
        "  start.sh / start.bat       launch scripts (Java 17 or newer)\n\n"
        "The shared mods are what make the optimized client's ragdoll deaths,\n"
        "voice chat, Better Combat and sound physics work; a minimal client can\n"
        "join too. Delete a jar from mods/ if you do not want its feature. Voice\n"
        "chat uses UDP 24454 - open it or set its port in voicechat/.\n\n"
        "First run\n"
        "  1. Set eula=true in eula.txt (accepting Mojang's EULA).\n"
        "  2. MEM=8G ./start.sh        Windows: start.bat\n"
        "  3. The server starts on chalet; in the console: /b4c start chalet\n\n"
        "Play a bundled map\n"
        "  All five worlds are already unpacked and have a complete, checked arena\n"
        "  (spawns, hostage, extraction, border and two intro points). The server\n"
        "  starts on chalet. For another map set level-name=<map-id> in\n"
        "  server.properties, restart, then /b4c start <map-id>.\n\n"
        "  Bundled maps:\n%s\n\n"
        "  Ready arenas:\n%s\n\n"
        "  Map authoring (new maps): put a world folder or .zip in mods/B4C/maps/,\n"
        "  then /b4c arena classify <file-or-folder> <name>; set the world in\n"
        "  server.properties, restart, and use /b4c arena teleport, setspawn,\n"
        "  intro pos, setworldborder and check before /b4c start.\n\n"
        "Content\n"
        "  Maps and music come from github.com/Meralchen/B4C (maps/, music/).\n"
        "  The sync is on by default; config/tacticalmc.json holds the settings.\n"
        "  New archives dropped into config/tacticalmc/content/maps/ are picked up\n"
        "  by /fps maps without a restart. Music runs on the client; only Ogg\n"
        "  Vorbis plays, so convert other files with\n"
        "  ffmpeg -i track.opus -c:a libvorbis track.ogg.\n"
    ) % (version, LOADER, MC, LOADER, len(jars) - 1, SHARED_FEATURES,
         "\n".join(map_lines), "\n".join(install_lines))

    entries = [
        ("README-b4c-taxtixlemc.txt", readme.encode()),
        ("server.properties", properties.encode()),
        ("start.sh", start_sh),
        ("start.bat", start_bat),
        ("eula.txt", b"# Set this to true once you accept https://aka.ms/MinecraftEULA\neula=false\n"),
    ]
    if os.path.isfile(SERVER_LAUNCHER):
        with open(SERVER_LAUNCHER, "rb") as handle:
            entries.append(("fabric-server-launch.jar", handle.read()))
    else:
        print("warning: server/fabric-server-launch.jar is missing; the launch "
              "script downloads it on first run", file=sys.stderr)
    for jar in jars:
        with open(jar, "rb") as handle:
            entries.append(("mods/" + os.path.basename(jar), handle.read()))
    for path in maps:
        with open(path, "rb") as handle:
            payload = handle.read()
        entries.append(("config/tacticalmc/content/maps/" + os.path.basename(path), payload))
        entries.append(("mods/B4C/maps/" + os.path.basename(path), payload))
    entries.extend(world_entries)
    entries.extend(arena_entries)
    entries.append(("mods/B4C/maps/README.txt", (
        "B4C map drop folder\n"
        "==================\n\n"
        "Put a world folder or a .zip containing level.dat here, then run:\n"
        "  /b4c arena classify <file-or-folder> <name>\n"
        "  /b4c arena teleport <name>\n"
        "  /b4c arena setspawn hostage\n"
        "  /b4c arena setspawn attackers\n"
        "  /b4c arena setspawn defenders\n"
        "  /b4c arena setspawn extraction\n"
        "  /b4c arena intro pos 1\n"
        "  /b4c arena intro pos 2\n"
        "  /b4c arena setworldborder\n"
        "  /b4c arena check <name>\n\n"
        "Until check passes, /b4c start refuses to run the map.\n").encode()))
    return entries


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--version", default=None)
    parser.add_argument("--jar", default=None, help="the built B4C TaxtixleMC jar")
    parser.add_argument("--out", default=os.path.join(ROOT, "tacticalmc", "dist"))
    args = parser.parse_args()

    version = args.version
    if version is None:
        for line in read(os.path.join(ROOT, "tacticalmc", "gradle.properties")).splitlines():
            if line.startswith("mod_version="):
                version = line.split("=", 1)[1].strip()
    if not version:
        fail("no version: pass --version or set mod_version in gradle.properties")

    jar = args.jar
    if jar is None:
        built = os.path.join(ROOT, "tacticalmc", "build", "libs",
                             "b4c-taxtixlemc-%s.jar" % version)
        if not os.path.isfile(built):
            fail("no jar at %s; build it or pass --jar" % built)
        jar = built
    if not os.path.isfile(jar):
        fail("jar not found: " + jar)

    required = [jar] + [pick(prefix) for prefix, _ in REQUIRED]
    # The optimized pack is the mod plus every jar of the FPS Craft client, which
    # already includes the four dependencies.
    optimized = [jar] + jar_files()
    names = [os.path.basename(p) for p in optimized]
    if len(names) != len(set(names)):
        fail("duplicate jar names in the optimized pack")
    server_jars = [jar] + [p for p in jar_files() if mod_environment(p) != "client"]

    print("minimal client (%d jars):" % len(required))
    print("  %-46s %8d bytes" % (os.path.basename(jar), os.path.getsize(jar)))
    for (prefix, why), item in zip(REQUIRED, required[1:]):
        print("  %-46s %8d bytes  %s" % (os.path.basename(item),
                                         os.path.getsize(item), why))
    print("optimized client (%d jars): the mod plus all %d FPS Craft mods"
          % (len(optimized), len(optimized) - 1))
    print("server (%d jars): the mod plus %d shared client/server mods"
          % (len(server_jars), len(server_jars) - 1))

    os.makedirs(args.out, exist_ok=True)
    client = os.path.join(args.out, "b4c-taxtixlemc-%s-client.zip" % version)
    optimized_zip = os.path.join(args.out, "b4c-taxtixlemc-%s-client-optimized.zip" % version)
    server = os.path.join(args.out, "b4c-taxtixlemc-%s-server.zip" % version)
    write_zip(client, minimal_client_entries(required, version))
    write_zip(optimized_zip, optimized_client_entries(optimized, version))
    write_zip(server, server_entries(server_jars, version), executable=("start.sh",))

    sums = os.path.join(args.out, "SHA256SUMS.txt")
    with open(sums, "w", encoding="utf-8") as handle:
        for path in (jar, client, optimized_zip, server):
            handle.write("%s  %s\n" % (sha256(path), os.path.basename(path)))
    print("\nbundled maps in the server pack: %d" % len(map_files()))
    for path in (client, optimized_zip, server, sums):
        print("%-56s %10d bytes" % (os.path.basename(path), os.path.getsize(path)))
    print("\nbuilt in " + args.out)


if __name__ == "__main__":
    main()
