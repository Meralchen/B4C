#!/usr/bin/env python3
"""Build the downloadable B4C TaxtixleMC packs.

Two client flavours and one prebuilt server, all offline: every jar comes from
this repository, and the server carries the map archives so a fresh install
never needs GitHub.

  b4c-taxtixlemc2-<v>-client.zip            minimal client: the mod and the four jars
                                       it needs (Fabric API, CGM, Framework,
                                       Forge Config API Port)
  b4c-taxtixlemc2-<v>-client-optimized.zip  the same plus every mod from the original
                                       FPS Craft client pack - Sodium, Iris,
                                       voice chat, Better Combat and the rest,
                                       35 jars in all
  b4c-taxtixlemc2-<v>-server.zip            prebuilt dedicated server: launcher, the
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
import glob
import hashlib
import json
import os
import re
import sys
import xml.etree.ElementTree as ElementTree
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from launcher_script import render as render_launcher  # noqa: E402
MODS = os.path.join(ROOT, "tacticalmc", "pack", "mods")
MAPS = os.path.join(ROOT, "maps")
TEMPLATES = os.path.join(ROOT, "tacticalmc", "pack", "templates")
SERVER_LAUNCHER = os.path.join(ROOT, "tacticalmc", "pack", "server", "fabric-server-launch.jar")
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
# Every server download carries the five worlds whose boot check passes.
PREINSTALLED_MAPS = (
    ("chalet", "Chalet.zip"),
    ("house", "House.zip"),
    ("frutiger-aero-mall-1-1", "FRUTIGER AERO MALL 1.1.zip"),
    ("frutiger-aero-spawn", "frutiger-aero-spawn.zip"),
    ("gta-5-galaxy-super-yacht", "gta-5-galaxy-super-yacht.zip"),
)
# rus has no terrain in any archive (every region chunk is air), so it can never
# pass the boot check and is not shipped: a download must not contain a map the
# lobby will never offer.
EXCLUDED_MAPS = ("rus.zip", "rus.rar")
ARENAS = os.path.join(MAPS, "arenas")
SHARED_FEATURES = ("Fabric API, MrCrayfish's Gun Mod, Framework, Forge Config API "
                   "Port, Noisium,\n"
                   "                             voice chat, Better Combat, "
                   "Player Animator, Emotecraft,\n"
                   "                             Sound Physics, Entity Culling, "
                   "FerriteCore, Lithium, Krypton")


def spawn_point(level_dat):
    """The world spawn stored in a level.dat, so the two map copies can be checked."""
    import gzip
    raw = gzip.decompress(level_dat)
    point = []
    for name in ("SpawnX", "SpawnY", "SpawnZ"):
        key = b"\x03" + len(name).to_bytes(2, "big") + name.encode()
        index = raw.find(key)
        if index < 0:
            fail("level.dat has no %s" % name)
        start = index + len(key)
        point.append(int.from_bytes(raw[start:start + 4], "big", signed=True))
    return tuple(point)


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
    """The launcher the pack ships, in the exact bytes the zip stores.

    The shared renderer keeps the template bytes (a text read would rewrite
    CRLF to LF, which cmd.exe mis-parses) and validates ASCII, CRLF and that
    every placeholder is filled. 17 is what tacticalmc/build.gradle targets.
    """
    try:
        return render_launcher(os.path.join(TEMPLATES, name), {
            "__MC__": MC,
            "__LOADER__": LOADER,
            "__JAVA__": "17",
            "FPS Craft": "B4C TaxtixleMC",
        })
    except ValueError as error:
        fail(str(error))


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
        (".minecraft/README-b4c-taxtixlemc2.txt", readme.encode()),
        # The voice-chat mod stays installed and working; its red status HUD
        # icon is hidden because the footage never shows one and it would sit
        # in the MAP_INTRO, ROUND_END and celebration frames.
        (".minecraft/config/voicechat/voicechat-client.properties",
         b"hide_icons=true\n"),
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
        "b4c-taxtixlemc2-%s-client-optimized.zip adds the full FPS Craft client mod\n"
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
        + "This is the full pack: B4C TaxtixleMC plus the FPS Craft client mods,\n"
        "so the performance and visual mods the game was tuned around are all\n"
        "present except EMC's Ragdolls: its Give Up bleed-out leaves a round\n"
        "with a downed player instead of a death the match can handle, so it\n"
        "ships separately as an optional mod.\n\n"
        "If you want only what B4C TaxtixleMC needs, import\n"
        "b4c-taxtixlemc2-%s-client.zip instead.\n\nContents (%d jars)\n%s\n"
        % (version, len(jars), client_listing(jars))
        + "\nSome of these change how the game feels: Better Combat alters melee,\n"
        "Player Animator animates movement, and Simple Voice Chat needs the\n"
        "server to run its mod (the B4C TaxtixleMC server pack does).\n"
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
        and name.lower() not in EXCLUDED_MAPS
    )


def server_entries(jars, version):
    properties = read(os.path.join(TEMPLATES, "server.properties"))
    properties = properties.replace("motd=FPS Craft - 6v6 Hostage Rescue",
                                    "motd=B4C TaxtixleMC - 6v6 Hostage Rescue")
    # The pack ships every world; start on chalet by default.
    properties = properties.replace("level-name=world", "level-name=chalet")
    start_sh = launcher_script("start.sh")
    start_bat = launcher_script("start.bat")
    start_all = launcher_script("start-all.sh")
    stop_all = launcher_script("stop-all.sh")
    stop_all_bat = launcher_script("stop-all.bat")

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
        with open(os.path.join(world, "level.dat"), "rb") as handle:
            shipped_spawn = spawn_point(handle.read())
        with zipfile.ZipFile(os.path.join(MAPS, archive)) as archive_zip:
            archive_spawn = spawn_point(archive_zip.read("level.dat"))
        if shipped_spawn != archive_spawn:
            fail("map %s spawns at %s in maps/extracted but %s in %s"
                 % (map_id, shipped_spawn, archive_spawn, archive))
    map_lines = ["  %s/%s" % (map_id, archive) for map_id, archive in PREINSTALLED_MAPS]
    install_lines = ["  %s - world and arena JSON installed (offered only when the boot check passes)" % map_id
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
        "  <map>/                     the five validated worlds, already unpacked\n"
        "  config/tacticalmc/arenas/  ready arenas with spawns, border and intro\n"
        "  config/tacticalmc/content/maps/   the five archives, one copy each\n"
        "                             (sync and map-authoring inbox in one)\n"
        "  server.properties          default level-name=chalet\n"
        "  start.sh                   full five-map lobby (Unix; runs start-all.sh)\n"
        "  start-all.sh               the same rotation explicitly\n"
        "  stop-all.sh                stops them again\n"
        "  start.bat                  the same five-map lobby on Windows\n"
        "  stop-all.bat               stops it again on Windows\n\n"
        "The shared mods are what make the optimized client's voice chat,\n"
        "Better Combat and sound physics work; a minimal client can\n"
        "join too. Delete a jar from mods/ if you do not want its feature. Voice\n"
        "chat uses UDP 24454 - open it or set its port in voicechat/.\n\n"
        "First run\n"
        "  1. ./start.sh             starts the lobby and all five maps with 1G\n"
        "                             per server (about 5G total). On a 16G host\n"
        "                             MEM=2G ./start.sh gives each map more room.\n"
        "                             On Windows run start.bat; it prepares and\n"
        "                             starts the same five maps, one server each.\n"
        "  2. Join 127.0.0.1:25566, the lobby port (25565 is chalet's game server\n"
        "     and bypasses the queue). The lobby lists chalet, house, mall, spawn\n"
        "     and yacht as each world passes its boot check; pick RANDOM or a map.\n"
        "  3. ./stop-all.sh stops every map again.\n\n"
        "Play a bundled map\n"
        "  The five validated worlds are unpacked, and start.sh (or start-all.sh)\n"
        "  starts the lobby plus one game server per map so every one of them can\n"
        "  be chosen.\n"
        "  A map is offered only after its own boot check validates every spawn,\n"
        "  the hostage, the extraction, the border and the intro points on that\n"
        "  level. The rus world is not shipped: its region files contain no blocks,\n"
        "  so no boot check can ever pass and it is never advertised.\n\n"
        "  start.sh writes one shared ticket secret into config/tacticalmc.json\n"
        "  and signs every lobby ticket with it, so the per-map servers accept the\n"
        "  ticket even though they do not run the lobby. For two clients it starts\n"
        "  with minPlayersToStart=2; set B4C_MIN_PLAYERS=12 for a full match. For\n"
        "  players on other machines set publicHost in config/tacticalmc.json and\n"
        "  open the game ports and lobby port 25566.\n\n"
        "  Bundled maps:\n%s\n\n"
        "  Bundled arena files:\n%s\n\n"
        "  Map authoring (new maps): put a world folder or .zip in\n"
        "  config/tacticalmc/content/maps/, then\n"
        "  /b4c arena classify <file-or-folder> <name>; set the world in\n"
        "  server.properties, restart, and use /b4c arena teleport, setspawn,\n"
        "  intro pos, setworldborder and check before the lobby deals it.\n\n"
        "Content\n"
        "  Maps and music come from github.com/Meralchen/B4C (maps/, music/).\n"
        "  The sync is on by default; config/tacticalmc.json holds the settings.\n"
        "  New archives dropped into config/tacticalmc/content/maps/ are picked up\n"
        "  by /b4c maps and /b4c arena classify without a restart. Music runs on\n"
        "  the client; only Ogg Vorbis plays, so convert other files with\n"
        "  ffmpeg -i track.opus -c:a libvorbis track.ogg.\n"
    ) % (version, LOADER, MC, LOADER, len(jars) - 1, SHARED_FEATURES,
         "\n".join(map_lines), "\n".join(install_lines))

    entries = [
        ("README-b4c-taxtixlemc2.txt", readme.encode()),
        ("server.properties", properties.encode()),
        ("start.sh", start_sh),
        ("start.bat", start_bat),
        ("start-all.sh", start_all),
        ("stop-all.sh", stop_all),
        ("stop-all.bat", stop_all_bat),
        ("eula.txt", b"# Launching this pack accepts https://aka.ms/MinecraftEULA\neula=true\n"),
    ]
    if os.path.isfile(SERVER_LAUNCHER):
        with open(SERVER_LAUNCHER, "rb") as handle:
            entries.append(("fabric-server-launch.jar", handle.read()))
    else:
        print("warning: tacticalmc/pack/server/fabric-server-launch.jar is missing; the launch "
              "script downloads it on first run", file=sys.stderr)
    for jar in jars:
        with open(jar, "rb") as handle:
            entries.append(("mods/" + os.path.basename(jar), handle.read()))
    for path in maps:
        with open(path, "rb") as handle:
            payload = handle.read()
        entries.append(("config/tacticalmc/content/maps/" + os.path.basename(path), payload))
    entries.extend(world_entries)
    entries.extend(arena_entries)
    return entries


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--version", default=None)
    parser.add_argument("--jar", default=None, help="the built B4C TaxtixleMC jar")
    parser.add_argument("--out", default=os.path.join(ROOT, "tacticalmc", "dist"))
    parser.add_argument("--skip-doc-check", action="store_true",
                        help="assemble a local runtime without rewriting release claims")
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
                             "b4c-taxtixlemc2-%s.jar" % version)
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
    client = os.path.join(args.out, "b4c-taxtixlemc2-%s-client.zip" % version)
    optimized_zip = os.path.join(args.out, "b4c-taxtixlemc2-%s-client-optimized.zip" % version)
    server = os.path.join(args.out, "b4c-taxtixlemc2-%s-server.zip" % version)
    write_zip(client, minimal_client_entries(required, version))
    write_zip(optimized_zip, optimized_client_entries(optimized, version))
    write_zip(server, server_entries(server_jars, version),
              executable=("start.sh", "start-all.sh"))

    sums = os.path.join(args.out, "SHA256SUMS.txt")
    entries = [(sha256(path), os.path.basename(path))
               for path in (jar, client, optimized_zip, server)]
    with open(sums, "w", encoding="utf-8") as handle:
        for digest, name in entries:
            handle.write("%s  %s\n" % (digest, name))
    if not args.skip_doc_check:
        write_claims(version, entries, sha256(sums))
    print("\nbundled maps in the server pack: %d" % len(map_files()))
    for path in (client, optimized_zip, server, sums):
        print("%-56s %10d bytes" % (os.path.basename(path), os.path.getsize(path)))
    print("\nbuilt in " + args.out)


def test_totals():
    """Tests and failures from the last `./gradlew test`, so claims match the tree."""
    tests = failures = 0
    files = glob.glob(os.path.join(ROOT, "tacticalmc", "build", "test-results", "test", "*.xml"))
    if not files:
        fail("run ./gradlew test first: no test results to claim in tacticalmc/build/test-results/test")
    for path in files:
        root = ElementTree.parse(path).getroot()
        tests += int(root.get("tests", 0))
        failures += int(root.get("failures", 0)) + int(root.get("errors", 0))
    if failures:
        fail("%d test failure(s) in the last run; the packs cannot claim a green build" % failures)
    return tests


def claims_block(entries):
    return "\n".join(["```"] + ["%s  %s" % item for item in entries] + ["```"])


def write_claims(version, entries, sums_digest):
    """One generated source for the digests and test count every document quotes.

    Also refuses a document that still quotes a digest line from an older
    build: every asset line in the quoted documents must be one this build
    produced, so a stale block cannot survive a rebuild.
    """
    tests = test_totals()
    block = claims_block(entries + [(sums_digest, "SHA256SUMS.txt")])
    out_dir = os.path.join(ROOT, "docs", "generated")
    os.makedirs(out_dir, exist_ok=True)
    body = "\n".join([
        "# Build claims",
        "",
        "<!-- Generated by tacticalmc/tools/build_packs.py from SHA256SUMS.txt. Do not edit. -->",
        "",
        "Build: b4c-taxtixlemc2 %s" % version,
        "",
        block,
        "",
        "Tests: %d run, 0 failed (`./gradlew test --rerun-tasks`)." % tests,
        "",
    ])
    problems = []
    allowed = {digest for digest, _ in entries} | {sums_digest}
    asset_line = re.compile(r"(?m)^([0-9a-f]{64})  (b4c-taxtixlemc2-\S+|SHA256SUMS\.txt)$")
    short_digest = re.compile(r"\b([0-9a-f]{8})(?:\.\.\.|\u2026)")
    allowed_prefixes = {digest[:8] for digest in allowed}
    quoted = ["README.md", "evidence/2.0.0/README.md", "docs/12-TEST-PLAN-AND-RESULTS.md"]
    for relative in quoted:
        path = os.path.join(ROOT, relative)
        if not os.path.isfile(path):
            problems.append("%s is missing" % relative)
            continue
        with open(path, "r", encoding="utf-8") as handle:
            text = handle.read()
        for digest, name in entries:
            if "%s  %s" % (digest, name) not in text:
                problems.append("%s has no %s line for %s" % (relative, digest[:12], name))
        for match in asset_line.finditer(text):
            if match.group(1) not in allowed:
                problems.append("%s quotes %s for %s, which this build did not produce"
                                % (relative, match.group(1)[:12], match.group(2)))
        for prefix in short_digest.findall(text):
            if prefix not in allowed_prefixes:
                problems.append("%s quotes %s\u2026, which this build did not produce"
                                % (relative, prefix))
    plan = os.path.join(ROOT, "docs", "12-TEST-PLAN-AND-RESULTS.md")
    if os.path.isfile(plan):
        with open(plan, "r", encoding="utf-8") as handle:
            if ("%d tests" % tests) not in handle.read():
                problems.append("docs/12-TEST-PLAN-AND-RESULTS.md does not say %d tests" % tests)
    if problems:
        fail("the documents disagree with the build; update them from docs/generated/CLAIMS.md:\n  "
             + "\n  ".join(problems))
    with open(os.path.join(out_dir, "CLAIMS.md"), "w", encoding="utf-8") as handle:
        handle.write(body)


if __name__ == "__main__":
    main()
