#!/usr/bin/env python3
"""Build the downloadable FPS Craft modpack.

Every artifact ends up in dist/ (or --out) with the mod jars inside, so a
release needs no launcher-side downloading:

  fpscraft-<v>-modpack.zip  Prism/MultiMC instance, every client jar in .minecraft/mods
  fpscraft-<v>-server.zip   dedicated server: shared + server-only jars, start scripts
  fpscraft-<v>.mrpack       Modrinth pack format for Modrinth App/Prism/ATLauncher
  fpscraft-<v>.jar          the mod on its own
  mods.json                 every mod: id, name, version, side, licence, size, SHA-512, source
  SHA256SUMS.txt            checksums of all of the above
  RELEASE-NOTES.md          the release body

Jars committed in modpack/mods/ are the primary source: each jar's
fabric.mod.json is read to get its id, name, version and environment, so
client-only mods never land in the server archive and a pinned mod is skipped
before its download when the same id is already supplied locally. The remaining
pins in modpack/pins.json are resolved by Modrinth version id to their real CDN
URL, size and hashes, and SHA-1/SHA-512 are re-checked before writing.

Archives are byte-reproducible: every entry is written with a fixed timestamp,
so the same jars produce the same zip on any machine.

Usage:
  python3 tools/build_modpack.py [--version 1.0.0] [--out dist] [--cache DIR]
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
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from launcher_script import render as render_launcher  # noqa: E402
PINS = os.path.join(ROOT, "modpack", "pins.json")
DEFAULT_CACHE = os.environ.get("FPCRAFT_CACHE", "/tmp/fpscraft-modpack-cache")
UA = "fpscraft-modpack-builder/3.1"
ZIP_DATE = (2026, 1, 1, 0, 0, 0)

TEMPLATES = os.path.join(ROOT, "modpack", "templates")


def template(name, version=None, mc=None, loader=None, java=None):
    """Read a file from modpack/templates and fill its placeholders."""
    with open(os.path.join(TEMPLATES, name), encoding="utf-8") as fh:
        text = fh.read()
    if version is not None:
        text = text.replace("__VERSION__", version)
    if mc is not None:
        text = text.replace("__MC__", mc).replace("__LOADER__", loader)
    if java is not None:
        text = text.replace("__JAVA__", java)
    if "__" in text:
        die("%s still has an unfilled placeholder" % name)
    return text


def launcher_script(name, mc, loader):
    """The launcher the pack ships, in the exact bytes the zip stores.

    The shared renderer keeps the template bytes (a text read would rewrite
    CRLF to LF, which cmd.exe mis-parses) and validates ASCII, CRLF and that
    every placeholder is filled. 21 is what mod/build.gradle targets.
    """
    try:
        return render_launcher(os.path.join(TEMPLATES, name), {
            "__MC__": mc,
            "__LOADER__": loader,
            "__JAVA__": "21",
        })
    except ValueError as error:
        die(str(error))


def die(message):
    raise SystemExit("error: " + message)


def curl_json(url):
    out = subprocess.run(["curl", "-sS", "-L", "-A", UA, url], capture_output=True, text=True)
    if out.returncode != 0:
        die("curl failed for %s: %s" % (url, out.stderr.strip()))
    try:
        return json.loads(out.stdout)
    except json.JSONDecodeError:
        die("bad JSON from %s (first 200 bytes: %r)" % (url, out.stdout[:200]))


def digest(path):
    sha1, sha512 = hashlib.sha1(), hashlib.sha512()
    size = 0
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            sha1.update(chunk)
            sha512.update(chunk)
            size += len(chunk)
    return sha1.hexdigest(), sha512.hexdigest(), size


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def download(url, name, cache, expect_sha1=None):
    os.makedirs(cache, exist_ok=True)
    dest = os.path.join(cache, name)
    if os.path.exists(dest) and expect_sha1 and digest(dest)[0] != expect_sha1:
        os.remove(dest)
    if not os.path.exists(dest):
        tmp = dest + ".part"
        res = subprocess.run(["curl", "-sS", "-L", "-A", UA, "-o", tmp, url], capture_output=True, text=True)
        if res.returncode != 0:
            die("download failed for %s: %s" % (url, res.stderr.strip()))
        os.replace(tmp, dest)
    sha1, sha512, size = digest(dest)
    if expect_sha1 and sha1 != expect_sha1:
        die("SHA-1 mismatch for %s: %s != pinned %s" % (name, sha1, expect_sha1))
    return {"path": dest, "url": url, "sha1": sha1, "sha512": sha512, "size": size}


def resolve_modrinth(version_id, cache):
    data = curl_json("https://api.modrinth.com/v2/version/%s" % version_id)
    files = [f for f in data.get("files", []) if f.get("primary")] or data.get("files", [])
    if not files:
        die("Modrinth version %s has no files" % version_id)
    f = files[0]
    got = download(f["url"], f["filename"], cache, expect_sha1=f["hashes"]["sha1"])
    if got["sha512"] != f["hashes"]["sha512"]:
        die("SHA-512 mismatch for %s against Modrinth metadata" % f["filename"])
    got["filename"] = f["filename"]
    got["version"] = data.get("version_number", version_id)
    return got


def resolve_framework(spec, cache):
    data = curl_json("https://api.github.com/repos/%s/releases/tags/%s" % (spec["repo"], spec["tag"]))
    for asset in data.get("assets", []):
        if asset["name"] == spec["asset"]:
            got = download(asset["browser_download_url"], spec["asset"], cache)
            got["filename"] = spec["asset"]
            got["version"] = spec["tag"]
            return got
    names = [a["name"] for a in data.get("assets", [])]
    die("asset %s not found in %s %s (has: %s)"
        % (spec["asset"], spec["repo"], spec["tag"], ", ".join(names)))


def jar_meta(path):
    """Read a jar's fabric.mod.json so the pack can classify it."""
    try:
        with zipfile.ZipFile(path) as zf:
            meta = json.loads(zf.read("fabric.mod.json"))
    except (KeyError, zipfile.BadZipFile, json.JSONDecodeError):
        return None
    dep = meta.get("depends") or {}
    env = meta.get("environment", "*")
    return {
        "id": meta.get("id"),
        "name": meta.get("name") or meta.get("id"),
        "version": meta.get("version"),
        "environment": env,
        "minecraft": dep.get("minecraft"),
        "license": meta.get("license"),
    }


def side_of(environment):
    if environment == "client":
        return "client"
    if environment == "server":
        return "server"
    return "both"


def local_jars():
    """Jars committed in modpack/mods plus locally built ones in modpack/libs."""
    found = []
    for sub in ("mods", "libs"):
        folder = os.path.join(ROOT, "modpack", sub)
        if not os.path.isdir(folder):
            continue
        for name in sorted(os.listdir(folder)):
            if name.lower().endswith(".jar"):
                path = os.path.join(folder, name)
                if os.path.isfile(path):
                    found.append(path)
    return found


def write_zip(path, entries):
    """Write a reproducible zip. entries: (arcname, bytes|path[, mode])."""
    tmp = path + ".tmp"
    with zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
        for arcname, source, *rest in entries:
            mode = rest[0] if rest else 0o644
            data = source if isinstance(source, (bytes, bytearray)) else open(source, "rb").read()
            info = zipfile.ZipInfo(arcname, date_time=ZIP_DATE)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = (mode & 0xFFFF) << 16
            zf.writestr(info, data)
    os.replace(tmp, path)
    return path


def build_mrpack(pins, local_client, remote, manifest_text, out_path):
    files = []
    for e in remote:
        env = {"both": {"client": "required", "server": "required"},
               "client": {"client": "required", "server": "unsupported"},
               "server": {"client": "unsupported", "server": "required"}}[e["side"]]
        files.append({
            "path": "mods/" + e["filename"],
            "hashes": {"sha1": e["sha1"], "sha512": e["sha512"]},
            "env": env,
            "downloads": [e["url"]],
            "fileSize": e["size"],
        })
    index = {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": pins["version"],
        "name": pins["name"],
        "files": files,
        "dependencies": {"minecraft": pins["minecraft"], "fabric-loader": pins["fabric_loader"]},
    }
    entries = [
        ("modrinth.index.json", json.dumps(index, indent=2).encode()),
        ("mods.json", manifest_text.encode()),
        ("overrides/README.txt", template("README-overrides.txt", version=pins["version"]).encode()),
    ]
    for name, path in local_client.items():
        entries.append(("overrides/mods/" + name, path))
    return write_zip(out_path, entries)


def build_client_zip(pins, mods, manifest_text, out_path):
    top = "%s %s" % (pins["name"], pins["version"])
    entries = [
        (top + "/instance.cfg",
         ("InstanceType=OneSix\nname=%s %s\niconKey=default\nOverrideMemory=true\nMaxMemAlloc=4096\n"
          "MinMemAlloc=2048\njavaArchitecture=64\nJoinServerOnLaunch=false\n"
          % (pins["name"], pins["version"])).encode()),
        (top + "/mmc-pack.json", json.dumps({
            "formatVersion": 1,
            "components": [
                {"uid": "net.minecraft", "version": pins["minecraft"], "important": True},
                {"uid": "net.fabricmc.fabric-loader", "version": pins["fabric_loader"], "important": True},
            ],
        }, indent=2).encode()),
        (top + "/README.txt", template("README-client.txt", pins["version"], pins["minecraft"],
                                      pins["fabric_loader"]).encode()),
        (top + "/mods.json", manifest_text.encode()),
    ]
    for name, path in mods.items():
        entries.append((top + "/.minecraft/mods/" + name, path))
    return write_zip(out_path, entries)


def build_server_zip(pins, mods, manifest_text, out_path):
    entries = [("mods/" + name, path) for name, path in mods.items()]
    entries += [
        ("server.properties", template("server.properties").encode()),
        ("start.sh", launcher_script("start.sh", pins["minecraft"], pins["fabric_loader"]), 0o755),
        ("start.bat", launcher_script("start.bat", pins["minecraft"], pins["fabric_loader"])),
        ("eula.txt", b"# Set eula=true after reading https://aka.ms/MinecraftEULA\neula=false\n"),
        ("mods.json", manifest_text.encode()),
        ("README.txt", template("README-server.txt", pins["version"], pins["minecraft"],
                                 pins["fabric_loader"], java="21").encode()),
    ]
    return write_zip(out_path, entries)


def verify_zip(path, required):
    with zipfile.ZipFile(path) as zf:
        names = set(zf.namelist())
        missing = [n for n in required if n not in names]
        if missing:
            die("%s is missing %s" % (os.path.basename(path), ", ".join(missing)))
        return sorted(n for n in names if n.endswith(".jar"))


def write_release_notes(pins, manifest, path):
    groups = [("Client and server", "both"), ("Server only", "server"), ("Client only", "client")]
    lines = [
        "# %s %s" % (manifest["name"], manifest["version"]),
        "",
        "Minecraft %s / Fabric Loader %s. **Requires Java 21** (the mod is compiled "
        "for it; Prism's default Java 17 will not launch). Every mod is inside the "
        "archives: no launcher downloads, no hunting for jars."
        % (manifest["minecraft"], manifest["fabric_loader"]),
        "",
        "## Downloads",
        "",
        "| File | Use |",
        "|---|---|",
        "| `fpscraft-%s-modpack.zip` | Prism/MultiMC: Add instance -> Import from zip. All client mods inside. |" % manifest["version"],
        "| `fpscraft-%s-server.zip` | Dedicated server: all server mods, start.sh/start.bat, tuned server.properties. |" % manifest["version"],
        "| `fpscraft-%s.mrpack` | Modrinth App / Prism / ATLauncher import. |" % manifest["version"],
        "| `fpscraft-%s.jar` | Just the gamemode mod. |" % manifest["version"],
        "| `mods.json` | Every mod: id, name, version, side, licence, size, SHA-512, source. |",
        "| `SHA256SUMS.txt` | Checksums of every artifact. |",
        "",
        "## Mods in the pack",
        "",
    ]
    for title, side in groups:
        group = [m for m in manifest["mods"] if m["side"] == side]
        if not group:
            continue
        lines += ["### %s (%d)" % (title, len(group)), "", "| Mod | Version | Licence |", "|---|---|---|"]
        for m in group:
            label = m["name"]
            if m["id"] and m["id"] != m["name"]:
                label = "%s (%s)" % (m["name"], m["id"])
            lines.append("| %s | %s | %s |" % (label, m["version"], m.get("license") or "-"))
        lines.append("")
    lines += [
        "## Server performance",
        "",
        "The server pack ships C2ME (concurrent chunk generation, loading and "
        "serialisation across all cores), ServerCore, Async Locator, Lithium, "
        "FerriteCore, Krypton, ModernFix and Noisium; `start.sh` runs the JVM "
        "with Aikar's G1GC flags. `start.sh`/`start.bat` refuse to start on a "
        "Java older than 21 with a readable message.",
        "",
        "## First run",
        "",
        "1. Install a **JDK 21** and point `JAVA_HOME` at it (or put `java` 21 on PATH).",
        "2. Unzip the server pack, read `eula.txt`, set `eula=true`.",
        "3. `MEM=8G ./start.sh` (or `start.bat`), wait for `Done`.",
        "4. Console: `/fps solo` fills twelve seats and starts a match; `/fps start` waits for players.",
        "5. Import the client pack into Prism, select the Java 21 runtime, launch, press **Quick Match**.",
        "",
        "MrCrayfish's Gun Mod is GPL-3.0; the build in this pack is the 1.20.1 Fabric "
        "port, included at the repository owner's request. Framework is LGPL-2.1 and "
        "ForgeConfigAPIPort MPL-2.0. Every other licence is listed per mod above and "
        "in `mods.json`; check a mod's terms before redistributing publicly.",
        "",
        "Every archive is reopened at build time: each mod jar is present on the "
        "side it belongs to, client-only mods are absent from the server zip, and "
        "the embedded gamemode jar matches Gradle's output. The server archive is "
        "then booted once and must reach `Done` before the release is published.",
    ]
    with open(path, "w") as fh:
        fh.write("\n".join(lines) + "\n")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--version", default=None, help="release version (default: pins.json)")
    ap.add_argument("--out", default=os.path.join(ROOT, "dist"))
    ap.add_argument("--cache", default=DEFAULT_CACHE)
    args = ap.parse_args()

    pins = json.load(open(PINS))
    if args.version:
        pins["version"] = args.version
    version = pins["version"]
    os.makedirs(args.out, exist_ok=True)

    own = os.path.join(ROOT, "mod", "build", "libs", "fpscraft-%s.jar" % version)
    if not os.path.exists(own):
        die("build the mod first: %s is missing" % own)

    # Jars shipped in the repo are the primary source; pins only fill the gaps.
    local = {"fpscraft-%s.jar" % version: own}
    local_meta = {"fpscraft": {"id": "fpscraft", "name": "FPS Craft", "version": version,
                               "environment": "*", "license": "MIT", "minecraft": pins["minecraft"]}}
    local_by_file = {"fpscraft-%s.jar" % version: local_meta["fpscraft"]}
    for path in local_jars():
        name = os.path.basename(path)
        if name in local:
            continue
        meta = jar_meta(path)
        if meta is None:
            print("  warning: %s has no fabric.mod.json, skipped" % name)
            continue
        if meta["id"] in local_meta:
            print("  warning: %s (%s) is a duplicate of a jar already shipped, skipped"
                  % (name, meta["id"]))
            continue
        local[name] = path
        local_meta[meta["id"]] = meta
        local_by_file[name] = meta
        print("  local %-24s %-26s %-7s %s" % (meta["id"], meta["version"],
                                               meta["environment"], name))

    print("resolving Modrinth pins")
    remote = []
    for group, default_side in (("mods", "both"), ("server_mods", "server")):
        for mod in pins[group]:
            if mod.get("mod_id") and mod["mod_id"] in local_meta:
                print("  %-24s supplied by modpack/mods, pin skipped" % mod["slug"])
                continue
            e = resolve_modrinth(mod["modrinth_version"], args.cache)
            meta = jar_meta(e["path"]) or {}
            e.update(side=mod.get("side", default_side), slug=mod["slug"], why=mod["why"],
                     mod_id=meta.get("id") or mod.get("mod_id"), name=meta.get("name"),
                     environment=meta.get("environment", "*"), license=meta.get("license"))
            remote.append(e)
            print("  %-24s %-30s %9d B  sha1 %s" % (mod["slug"], e["version"], e["size"],
                                                    e["sha1"][:12]))

    fw = pins.get("framework")
    if fw and not (fw.get("mod_id") in local_meta):
        got = resolve_framework(fw, args.cache)
        meta = jar_meta(got["path"]) or {}
        got.update(side="both", slug="framework", why=fw["why"],
                   mod_id=meta.get("id") or fw.get("mod_id"), name=meta.get("name"),
                   environment=meta.get("environment", "*"), license=meta.get("license"))
        remote.append(got)
        print("  %-24s %-30s %9d B  sha1 %s" % ("framework", got["version"], got["size"],
                                                got["sha1"][:12]))
    elif fw:
        print("  %-24s supplied by modpack/mods, pin skipped" % "framework")

    client_mods, server_mods = {}, {}
    client_only, server_only = set(), set()
    manifest_mods = []
    for name, path in local.items():
        meta = local_by_file.get(name) or {}
        sha1, sha512, size = digest(path)
        side = side_of(meta.get("environment", "*"))
        if side != "server":
            client_mods[name] = path
        if side != "client":
            server_mods[name] = path
        if side == "client":
            client_only.add(name)
        elif side == "server":
            server_only.add(name)
        manifest_mods.append({
            "id": meta.get("id") or os.path.splitext(name)[0],
            "name": meta.get("name") or os.path.splitext(name)[0],
            "file": name,
            "version": meta.get("version") or version, "side": side,
            "environment": meta.get("environment", "*"), "license": meta.get("license"),
            "size": size, "sha512": sha512, "url": None,
            "why": "gamemode" if meta.get("id") == "fpscraft" else "bundled with the pack",
        })
    for e in remote:
        side = e["side"]
        if side != "server":
            client_mods[e["filename"]] = e["path"]
        if side != "client":
            server_mods[e["filename"]] = e["path"]
        if side == "client":
            client_only.add(e["filename"])
        elif side == "server":
            server_only.add(e["filename"])
        manifest_mods.append({
            "id": e.get("mod_id") or e["slug"], "name": e.get("name") or e["slug"],
            "file": e["filename"], "version": e["version"],
            "side": side, "environment": e.get("environment", "*"), "license": e.get("license"),
            "size": e["size"], "sha512": e["sha512"], "url": e["url"], "why": e["why"],
        })
    manifest_mods.sort(key=lambda m: (m["side"], m["name"].lower()))

    manifest = {
        "name": pins["name"], "version": version, "minecraft": pins["minecraft"],
        "fabric_loader": pins["fabric_loader"], "java": ">=21", "mods": manifest_mods,
    }
    manifest_text = json.dumps(manifest, indent=2) + "\n"

    mrpack = os.path.join(args.out, "fpscraft-%s.mrpack" % version)
    client_zip = os.path.join(args.out, "fpscraft-%s-modpack.zip" % version)
    server_zip = os.path.join(args.out, "fpscraft-%s-server.zip" % version)
    mod_jar = os.path.join(args.out, "fpscraft-%s.jar" % version)
    manifest_path = os.path.join(args.out, "mods.json")
    notes_path = os.path.join(args.out, "RELEASE-NOTES.md")

    build_mrpack(pins, {n: p for n, p in local.items() if n not in server_only},
                 remote, manifest_text, mrpack)
    build_client_zip(pins, client_mods, manifest_text, client_zip)
    build_server_zip(pins, server_mods, manifest_text, server_zip)
    shutil.copy2(own, mod_jar)
    with open(manifest_path, "w") as fh:
        fh.write(manifest_text)
    write_release_notes(pins, manifest, notes_path)

    root = "%s %s/" % (pins["name"], version)
    top = root + ".minecraft/mods/"
    client_jars = verify_zip(client_zip, [top + n for n in client_mods]
                             + [root + "mods.json", root + "README.txt"])
    server_jars = verify_zip(server_zip, ["mods/" + n for n in server_mods]
                             + ["start.sh", "server.properties", "mods.json", "README.txt"])
    verify_zip(mrpack, ["modrinth.index.json", "mods.json"])

    server_names = {os.path.basename(n) for n in server_jars}
    client_names = {os.path.basename(n) for n in client_jars}
    leaked = server_names & client_only
    missing = server_only - server_names
    if leaked:
        die("client-only jars in the server archive: %s" % ", ".join(sorted(leaked)))
    if missing:
        die("server-only jars missing from the server archive: %s" % ", ".join(sorted(missing)))
    if client_names & server_only:
        die("server-only jars in the client archive: %s" % ", ".join(sorted(client_names & server_only)))

    built_sha = sha256(own)
    for archive, prefix in ((client_zip, top), (server_zip, "mods/")):
        with zipfile.ZipFile(archive) as zf:
            got = hashlib.sha256(zf.read(prefix + "fpscraft-%s.jar" % version)).hexdigest()
        if got != built_sha:
            die("%s embeds a different fpscraft jar" % os.path.basename(archive))

    artifacts = [client_zip, server_zip, mrpack, mod_jar, manifest_path, notes_path]
    sums = os.path.join(args.out, "SHA256SUMS.txt")
    with open(sums, "w") as fh:
        for path in artifacts:
            fh.write("%s  %s\n" % (sha256(path), os.path.basename(path)))

    print("\nartifacts in %s" % args.out)
    for path in artifacts + [sums]:
        print("  %-34s %9d B  sha256 %s" % (os.path.basename(path), os.path.getsize(path),
                                            sha256(path)[:16]))
    print("mods: %d client / %d server / %d total"
          % (len(client_jars), len(server_jars), len(manifest_mods)))


if __name__ == "__main__":
    main()
