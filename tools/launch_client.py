#!/usr/bin/env python3
"""Launch a Fabric 1.20.1 client for local testing and the capture harness.

This is a small, dependency-free launcher that mirrors what Prism/MultiMC do:
resolve the version JSON chain, download the client jar, libraries, natives and
assets, then start KnotClient with the Fabric loader on the classpath.

Usage:
  python3 tools/launch_client.py --dir .work/client --username Dev \
      --jvm "-Dfpscraft.capture=true -Dfpscraft.captureDir=/abs/evidence/captures -Dfpscraft.serverPort=25565"

Everything downloaded is cached under --dir, so repeated launches are instant.
"""
import argparse
import concurrent.futures
import hashlib
import json
import os
import platform
import shutil
import subprocess
import sys
import urllib.request
import uuid
import zipfile

def offline_uuid(name):
    """The UUID a server in offline mode derives from a username."""
    digest = bytearray(hashlib.md5(("OfflinePlayer:" + name).encode()).digest())
    digest[6] = (digest[6] & 0x0F) | 0x30
    digest[8] = (digest[8] & 0x3F) | 0x80
    return str(uuid.UUID(bytes=bytes(digest)))


MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
FABRIC_PROFILE = "https://meta.fabricmc.net/v2/versions/loader/{mc}/{loader}/profile/json"
RESOURCES = "https://resources.download.minecraft.net/"


def fetch_json(url):
    with urllib.request.urlopen(url, timeout=60) as r:
        return json.load(r)


def download(url, dest, sha1=None):
    if os.path.exists(dest) and (sha1 is None or sha1_file(dest) == sha1):
        return dest
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    tmp = dest + ".part"
    with urllib.request.urlopen(url, timeout=120) as r, open(tmp, "wb") as fh:
        shutil.copyfileobj(r, fh)
    if sha1 and sha1_file(tmp) != sha1:
        os.remove(tmp)
        raise RuntimeError("sha1 mismatch for " + url)
    os.replace(tmp, dest)
    return dest


def sha1_file(path):
    h = hashlib.sha1()
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def os_matches(rules):
    if not rules:
        return True
    allowed = False
    for rule in rules:
        action = rule.get("action") == "allow"
        os_rule = rule.get("os", {})
        name = os_rule.get("name")
        if name is None:
            matches = True
        elif name == "linux":
            matches = sys.platform.startswith("linux")
        elif name == "osx":
            matches = sys.platform == "darwin"
        elif name == "windows":
            matches = sys.platform.startswith("win")
        else:
            matches = False
        if matches:
            allowed = action
    return allowed


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", default=".work/client")
    ap.add_argument("--mc", default="1.20.1")
    ap.add_argument("--loader", default="0.16.14")
    ap.add_argument("--username", default="Dev")
    ap.add_argument("--uuid", default="",
                    help="player UUID (default: the offline UUID for --username)")
    ap.add_argument("--width", type=int, default=1280)
    ap.add_argument("--height", type=int, default=720)
    ap.add_argument("--jvm", default="")
    ap.add_argument("--xmx", default="1400M")
    ap.add_argument("--java", default=os.environ.get("JAVA", os.path.expanduser("~/tools/jdk/bin/java")))
    ap.add_argument("--prepare-only", action="store_true")
    args = ap.parse_args()

    root = os.path.abspath(args.dir)
    os.makedirs(root, exist_ok=True)

    manifest = fetch_json(MANIFEST)
    version_url = next(v["url"] for v in manifest["versions"] if v["id"] == args.mc)
    version = fetch_json(version_url)
    fabric = fetch_json(FABRIC_PROFILE.format(mc=args.mc, loader=args.loader))

    client_jar = os.path.join(root, "versions", args.mc, args.mc + ".jar")
    download(version["downloads"]["client"]["url"], client_jar, version["downloads"]["client"]["sha1"])

    libraries = []
    for lib in version["libraries"] + fabric["libraries"]:
        if not os_matches(lib.get("rules")):
            continue
        downloads = lib.get("downloads", {})
        artifact = downloads.get("artifact")
        if artifact:
            path = os.path.join(root, "libraries", artifact["path"])
            libraries.append(path)
            download(artifact["url"], path, artifact.get("sha1"))
        elif lib.get("name") and lib.get("url"):
            # Fabric's profile uses bare maven coordinates instead of a downloads block.
            coords = lib["name"].split(":")
            if len(coords) >= 3:
                group, name, ver = coords[0], coords[1], coords[2]
                classifier = coords[3] if len(coords) > 3 else None
                rel = group.replace(".", "/") + "/" + name + "/" + ver + "/" + name + "-" + ver + \
                      (("-" + classifier) if classifier else "") + ".jar"
                path = os.path.join(root, "libraries", rel)
                libraries.append(path)
                download(lib["url"].rstrip("/") + "/" + rel, path)
        natives = lib.get("natives")
        if natives and "linux" in natives:
            classifier = natives["linux"].replace("${arch}", "64")
            nat = downloads.get("classifiers", {}).get(classifier)
            if nat:
                path = os.path.join(root, "libraries", nat["path"])
                download(nat["url"], path, nat.get("sha1"))
                natives_dir = os.path.join(root, "natives")
                os.makedirs(natives_dir, exist_ok=True)
                with zipfile.ZipFile(path) as z:
                    for name in z.namelist():
                        if name.endswith((".so", ".dll", ".dylib")):
                            with open(os.path.join(natives_dir, os.path.basename(name)), "wb") as out:
                                out.write(z.read(name))
                if path not in libraries:
                    libraries.append(path)

    # assets
    asset_index = version["assetIndex"]
    index_path = os.path.join(root, "assets", "indexes", asset_index["id"] + ".json")
    download(asset_index["url"], index_path, asset_index.get("sha1"))
    with open(index_path) as fh:
        index = json.load(fh)
    objects = []
    for name, obj in index["objects"].items():
        h = obj["hash"]
        objects.append((h, os.path.join(root, "assets", "objects", h[:2], h)))
    print("assets to check:", len(objects))

    def ensure(obj):
        h, dest = obj
        if os.path.exists(dest):
            return 0
        download(RESOURCES + h[:2] + "/" + h, dest, h)
        return 1

    with concurrent.futures.ThreadPoolExecutor(max_workers=16) as pool:
        fetched = sum(pool.map(ensure, objects))
    print("assets downloaded:", fetched)

    log4j = os.path.join(root, "log_config.xml")
    with open(log4j, "w") as fh:
        fh.write('<?xml version="1.0" encoding="UTF-8"?><Configuration status="WARN">'
                 '<Appenders><Console name="SysOut" target="SYSTEM_OUT"><PatternLayout pattern="[%d{HH:mm:ss}] [%t/%level]: %msg%n"/>'
                 '</Console></Appenders><Loggers><Root level="info"><AppenderRef ref="SysOut"/></Root></Loggers></Configuration>')

    classpath = os.pathsep.join(libraries + [client_jar])
    natives = os.path.join(root, "natives")
    cmd = [
        args.java,
        "-Xms512M", "-Xmx" + args.xmx,
        "-XX:+UseG1GC",
        "-Djava.library.path=" + natives,
        "-Dlog4j.configurationFile=" + log4j,
        "-Dfabric.gui.enabled=false",
        "-Dorg.lwjgl.util.NoChecks=true",
    ]
    if args.jvm:
        cmd += args.jvm.split()
    cmd += [
        "-cp", classpath,
        fabric["mainClass"],
        "--gameDir", root,
        "--assetsDir", os.path.join(root, "assets"),
        "--assetIndex", asset_index["id"],
        "--username", args.username,
        "--uuid", (args.uuid or offline_uuid(args.username)).replace("-", ""),
        "--accessToken", "0",
        "--userType", "legacy",
        "--versionType", "release",
        "--version", "fabric-loader-%s-%s" % (args.loader, args.mc),
        "--width", str(args.width),
        "--height", str(args.height),
        "--language", "en_us",
    ]
    print("launching:", " ".join(cmd[:8]), "...")
    if args.prepare_only:
        print("prepared", root)
        return 0
    os.chdir(root)
    return subprocess.call(cmd)


if __name__ == "__main__":
    sys.exit(main())
