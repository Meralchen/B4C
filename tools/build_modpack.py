#!/usr/bin/env python3
"""Build the FPS Craft modpack.

Produces two artifacts in dist/:

  fpscraft-1.0.0.mrpack          Modrinth pack format (Modrinth App, Prism, ATLauncher)
  fpscraft-1.0.0-modpack-prism.zip  ready-to-import Prism/MultiMC instance with every jar

Every downloadable mod is pinned by Modrinth version id in modpack/pins.json and
resolved to its real CDN URL, size, SHA-1 and SHA-512 at build time - nothing is
hand-copied. Framework comes from its GitHub release because MrCrayfish publishes
Fabric 1.20.1 builds there, not on Modrinth.

Mods with no published jar (the CGM Fabric port) and this mod itself are shipped
inside overrides/mods, because a Modrinth index entry needs a download URL.

Usage: python3 tools/build_modpack.py [--cgm path/to/cgm.jar]
"""
import argparse
import hashlib
import json
import os
import shutil
import subprocess
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CACHE = os.path.join("/tmp", "fpscraft-modpack-cache")
PINS = os.path.join(ROOT, "modpack", "pins.json")
UA = "fpscraft-modpack-builder/1.0"


def curl_json(url):
    out = subprocess.run(["curl", "-sS", "-L", "-A", UA, url], capture_output=True, text=True)
    if out.returncode != 0:
        raise SystemExit("curl failed for %s: %s" % (url, out.stderr.strip()))
    try:
        return json.loads(out.stdout)
    except json.JSONDecodeError:
        raise SystemExit("bad JSON from %s (first 200 bytes: %r)" % (url, out.stdout[:200]))


def digest(path):
    sha1, sha512 = hashlib.sha1(), hashlib.sha512()
    size = 0
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            sha1.update(chunk)
            sha512.update(chunk)
            size += len(chunk)
    return sha1.hexdigest(), sha512.hexdigest(), size


def download(url, name, expect_sha1=None):
    os.makedirs(CACHE, exist_ok=True)
    dest = os.path.join(CACHE, name)
    if os.path.exists(dest) and expect_sha1 and digest(dest)[0] != expect_sha1:
        os.remove(dest)
    if not os.path.exists(dest):
        tmp = dest + ".part"
        res = subprocess.run(["curl", "-sS", "-L", "-A", UA, "-o", tmp, url], capture_output=True, text=True)
        if res.returncode != 0:
            raise SystemExit("download failed for %s: %s" % (url, res.stderr.strip()))
        os.replace(tmp, dest)
    sha1, sha512, size = digest(dest)
    if expect_sha1 and sha1 != expect_sha1:
        raise SystemExit("SHA-1 mismatch for %s: %s != pinned %s" % (name, sha1, expect_sha1))
    return {"path": dest, "url": url, "sha1": sha1, "sha512": sha512, "size": size}


def resolve_modrinth(version_id):
    data = curl_json("https://api.modrinth.com/v2/version/%s" % version_id)
    files = [f for f in data.get("files", []) if f.get("primary")] or data.get("files", [])
    if not files:
        raise SystemExit("Modrinth version %s has no files" % version_id)
    f = files[0]
    got = download(f["url"], f["filename"], expect_sha1=f["hashes"]["sha1"])
    if got["sha512"] != f["hashes"]["sha512"]:
        raise SystemExit("SHA-512 mismatch for %s against Modrinth metadata" % f["filename"])
    got["filename"] = f["filename"]
    got["version"] = data.get("version_number", version_id)
    return got


def resolve_framework(spec):
    url = "https://api.github.com/repos/%s/releases/tags/%s" % (spec["repo"], spec["tag"])
    data = curl_json(url)
    for asset in data.get("assets", []):
        if asset["name"] == spec["asset"]:
            return download(asset["browser_download_url"], spec["asset"])
    names = [a["name"] for a in data.get("assets", [])]
    raise SystemExit("asset %s not found in %s %s (has: %s)"
                     % (spec["asset"], spec["repo"], spec["tag"], ", ".join(names)))


def write_index(pins, entries, local_jars, out_path):
    files = []
    for e in entries:
        files.append({
            "path": "mods/" + e["filename"],
            "hashes": {"sha1": e["sha1"], "sha512": e["sha512"]},
            "env": {"client": "required", "server": "required"},
            "downloads": [e["url"]],
            "fileSize": e["size"],
        })
    index = {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": pins["version"],
        "name": pins["name"],
        "files": files,
        "dependencies": {
            "minecraft": pins["minecraft"],
            "fabric-loader": pins["fabric_loader"],
        },
    }
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    tmp = out_path + ".tmp"
    with zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as zf:
        zf.writestr("modrinth.index.json", json.dumps(index, indent=2))
        zf.writestr("overrides/README.txt", OVERRIDE_README)
        for name, path in local_jars.items():
            zf.write(path, "overrides/mods/" + name)
    os.replace(tmp, out_path)
    return index


OVERRIDE_README = """FPS Craft - what is inside overrides/mods
=========================================

fpscraft-1.0.0.jar
    The gamemode. Type /fpscraft join in game.

cgm-fabric-1.20.1.jar
    MrCrayfish's Gun Mod, 1.20.1 Fabric port. It ships here because no repository
    publishes a jar for this port - it was built from source. See docs/14.

All other mods in this pack are downloaded by your launcher from Modrinth.
"""


def make_prism(pins, jars, out_path):
    with zipfile.ZipFile(out_path + ".tmp", "w", zipfile.ZIP_DEFLATED) as zf:
        top = "%s %s" % (pins["name"], pins["version"])
        zf.writestr(top + "/instance.cfg",
                    "InstanceType=OneSix\nname=%s %s\niconKey=default\nMaxMemAlloc=3072\n"
                    "MinMemAlloc=1024\njavaArchitecture=64\nJoinServerOnLaunch=false\n"
                    % (pins["name"], pins["version"]))
        zf.writestr(top + "/mmc-pack.json", json.dumps({
            "formatVersion": 1,
            "components": [
                {"uid": "net.minecraft", "version": pins["minecraft"], "important": True},
                {"uid": "net.fabricmc.fabric-loader", "version": pins["fabric_loader"], "important": True},
            ],
        }, indent=2))
        zf.writestr(top + "/README.txt", OVERRIDE_README)
        for name, path in jars.items():
            zf.write(path, top + "/.minecraft/mods/" + name)
    os.replace(out_path + ".tmp", out_path)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--cgm", default=os.path.join(ROOT, "modpack", "libs", "cgm-fabric-1.20.1.jar"))
    args = ap.parse_args()

    pins = json.load(open(PINS))
    os.makedirs(CACHE, exist_ok=True)
    entries = []

    print("resolving %d Modrinth mods" % len(pins["mods"]))
    for mod in pins["mods"]:
        e = resolve_modrinth(mod["modrinth_version"])
        print("  %-24s %-28s %8d B  sha1 %s" % (mod["slug"], e["version"], e["size"], e["sha1"][:12]))
        entries.append(e)

    fw = resolve_framework(pins["framework"])
    fw["filename"] = pins["framework"]["asset"]
    print("  %-24s %-28s %8d B  sha1 %s" % ("framework", pins["framework"]["tag"], fw["size"], fw["sha1"][:12]))
    entries.append(fw)

    local = {}
    own = os.path.join(ROOT, "mod", "build", "libs", "fpscraft-%s.jar" % pins["version"])
    if not os.path.exists(own):
        raise SystemExit("build the mod first: %s is missing" % own)
    local["fpscraft-%s.jar" % pins["version"]] = own

    if os.path.exists(args.cgm):
        os.makedirs(os.path.join(ROOT, "modpack", "libs"), exist_ok=True)
        shutil.copy2(args.cgm, os.path.join(ROOT, "modpack", "libs", "cgm-fabric-1.20.1.jar"))
        local["cgm-fabric-1.20.1.jar"] = args.cgm
        print("  bundled CGM from %s" % args.cgm)
    else:
        print("  WARNING: no CGM jar at %s - pack builds without it" % args.cgm)

    os.makedirs(os.path.join(ROOT, "dist"), exist_ok=True)
    mrpack = os.path.join(ROOT, "dist", "fpscraft-%s.mrpack" % pins["version"])
    prism = os.path.join(ROOT, "dist", "fpscraft-%s-modpack-prism.zip" % pins["version"])
    write_index(pins, entries, local, mrpack)
    make_prism(pins, {e["filename"]: e["path"] for e in entries} | local, prism)

    for path in (mrpack, prism):
        sha1, sha512, size = digest(path)
        print("%-46s %9d B  sha256 %s" % (os.path.basename(path), size, hashlib.sha256(open(path, "rb").read()).hexdigest()[:16]))
    print("mods in pack: %d downloaded + %d bundled" % (len(entries), len(local)))


if __name__ == "__main__":
    main()
