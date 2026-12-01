#!/usr/bin/env python3
"""Build the downloadable Tactical MC packs: one client instance, one server.

Both are offline: every jar comes from this repository. The CGM gun mod and its
two libraries, Fabric API and the Tactical MC jar are the whole dependency set,
and the jars are the ones the reference pack already ships in modpack/mods/, so
no launcher download and no third-party API is involved.

  tacticalmc-<v>-client.zip   Prism/MultiMC instance: import it and sign in
  tacticalmc-<v>-server.zip   prebuilt dedicated server: launch script + mods
  SHA256SUMS.txt              checksums of both

Usage:
  python3 tacticalmc/tools/build_packs.py [--version 1.0.0] [--jar PATH] [--out DIR]

Archives are byte-reproducible: every entry gets the same timestamp, so the same
inputs produce the same zip.
"""
import argparse
import hashlib
import json
import os
import shutil
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
MODS = os.path.join(ROOT, "modpack", "mods")
TEMPLATES = os.path.join(ROOT, "modpack", "templates")
SERVER_LAUNCHER = os.path.join(ROOT, "server", "fabric-server-launch.jar")
ZIP_DATE = (2026, 1, 1, 0, 0, 0)
MC = "1.20.1"
LOADER = "0.16.14"

# (glob prefix, why it is here). Fabric API and the gun mod are required; the two
# libraries are the ones CGM 1.4.20 declares.
WANTED = [
    ("fabric-api-", "Fabric API, required by the mod and by CGM"),
    ("cgm-", "MrCrayfish's Gun Mod, the weapon items and models"),
    ("framework-", "Framework, CGM's config and registration library"),
    ("forgeconfigapiport-", "Forge Config API Port, required by Framework"),
]


def fail(message):
    raise SystemExit("error: " + message)


def pick(prefix):
    candidates = sorted(
        name for name in os.listdir(MODS)
        if name.startswith(prefix) and name.endswith(".jar")
    )
    if not candidates:
        fail("no %s*.jar in %s" % (prefix, os.path.relpath(MODS, ROOT)))
    return os.path.join(MODS, candidates[-1])


def read(path):
    with open(path, encoding="utf-8") as handle:
        return handle.read()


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


def client_entries(jars, version):
    instance = (
        "InstanceType=OneSix\n"
        "name=Tactical MC %s\n"
        "iconKey=default\n"
        "notes=Tactical MC %s - 6v6 hostage rescue. Fabric %s for Minecraft %s.\n"
    ) % (version, version, LOADER, MC)
    pack = {
        "formatVersion": 1,
        "name": "Tactical MC %s" % version,
        "components": [
            {"uid": "net.minecraft", "version": MC, "important": True},
            {"uid": "net.fabricmc.fabric-loader", "version": LOADER},
        ],
    }
    readme = (
        "Tactical MC %s - client instance\n"
        "================================\n\n"
        "Import this zip: Prism Launcher -> Add Instance -> Import from zip\n"
        "(MultiMC: Add Instance -> Import from zip). Then sign in and start.\n\n"
        "The instance already contains:\n"
        "  mods/fabric-api            Fabric API\n"
        "  mods/cgm                   MrCrayfish's Gun Mod\n"
        "  mods/framework             CGM's registration and config library\n"
        "  mods/forgeconfigapiport    required by Framework\n"
        "  mods/tacticalmc-%s.jar   this gamemode\n\n"
        "First join: the client syncs the music folder from GitHub into\n"
        "resourcepacks/TacticalMC-Music.zip and plays it in the background.\n"
        "Interface: F1 shows the scoreboard, Tab the team board, R reloads.\n"
        "The server runs the match; join the server the operator gives you.\n"
    ) % (version, version)
    entries = [
        ("instance.cfg", instance.encode()),
        ("mmc-pack.json", (json.dumps(pack, indent=2) + "\n").encode()),
        (".minecraft/README-tacticalmc.txt", readme.encode()),
    ]
    for jar in jars:
        with open(jar, "rb") as handle:
            entries.append((".minecraft/mods/" + os.path.basename(jar), handle.read()))
    return entries


def server_entries(jars, version):
    properties = read(os.path.join(TEMPLATES, "server.properties"))
    properties = properties.replace("motd=FPS Craft - 6v6 Hostage Rescue",
                                    "motd=Tactical MC - 6v6 Hostage Rescue")
    start_sh = read(os.path.join(TEMPLATES, "start.sh"))
    start_sh = start_sh.replace("__MC__", MC).replace("__LOADER__", LOADER)
    start_sh = start_sh.replace("FPS Craft", "Tactical MC")
    start_bat = read(os.path.join(TEMPLATES, "start.bat"))
    start_bat = start_bat.replace("__MC__", MC).replace("__LOADER__", LOADER)
    start_bat = start_bat.replace("FPS Craft", "Tactical MC")
    readme = (
        "Tactical MC %s - dedicated server\n"
        "=================================\n\n"
        "Prebuilt: Fabric %s for Minecraft %s with every jar it needs, and the\n"
        "launcher that downloads Minecraft itself on the first start.\n\n"
        "Contents\n"
        "  fabric-server-launch.jar   Fabric %s launcher\n"
        "  mods/                      tacticalmc, fabric-api, cgm, framework,\n"
        "                             forgeconfigapiport\n"
        "  server.properties          tuned for a full 12-seat match\n"
        "  start.sh / start.bat       launch scripts (Java 21 required)\n\n"
        "First run\n"
        "  1. Set eula=true in eula.txt (accepting Mojang's EULA).\n"
        "  2. MEM=8G ./start.sh        Windows: start.bat\n"
        "  3. In the console: /fps maps sync     pull maps/ from GitHub\n"
        "                    /fps map install <archive>   unpack a map and build\n"
        "                                                an arena on its spawn\n"
        "     Then set level-name to the installed world, restart, /fps start <id>.\n"
        "  4. For a quick match on any flat spot: /fps start\n\n"
        "Content\n"
        "  Maps and music come from github.com/Meralchen/fpscraft (maps/, music/).\n"
        "  The sync is on by default; config/tacticalmc.json holds the settings.\n\n"
        "Music runs on the client. A track Minecraft cannot play (the .opus in\n"
        "music/) is skipped; convert it to .ogg to hear it.\n"
    ) % (version, LOADER, MC, LOADER)
    entries = [
        ("README-tacticalmc.txt", readme.encode()),
        ("server.properties", properties.encode()),
        ("start.sh", start_sh.encode()),
        ("start.bat", start_bat.encode()),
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
    return entries


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--version", default=None)
    parser.add_argument("--jar", default=None, help="the built tacticalmc jar")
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
                             "tacticalmc-%s.jar" % version)
        if not os.path.isfile(built):
            fail("no jar at %s; build it or pass --jar" % built)
        jar = built
    if not os.path.isfile(jar):
        fail("jar not found: " + jar)

    jars = [jar] + [pick(prefix) for prefix, _ in WANTED]
    print("mods in both packs:")
    for item in jars:
        print("  %-46s %8d bytes" % (os.path.basename(item), os.path.getsize(item)))

    os.makedirs(args.out, exist_ok=True)
    client = os.path.join(args.out, "tacticalmc-%s-client.zip" % version)
    server = os.path.join(args.out, "tacticalmc-%s-server.zip" % version)
    write_zip(client, client_entries(jars, version))
    write_zip(server, server_entries(jars, version), executable=("start.sh",))

    sums = os.path.join(args.out, "SHA256SUMS.txt")
    with open(sums, "w", encoding="utf-8") as handle:
        for path in (client, server):
            handle.write("%s  %s\n" % (sha256(path), os.path.basename(path)))
    print()
    for path in (client, server, sums):
        print("%-52s %10d bytes" % (os.path.basename(path), os.path.getsize(path)))
    print("\nbuilt in " + args.out)


if __name__ == "__main__":
    main()
