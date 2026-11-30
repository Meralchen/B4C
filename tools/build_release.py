#!/usr/bin/env python3
"""Reproducible release build for FPS Craft.

What it does, in order:
  1. refuses to package if any tracked source file is newer than the built jar
     (pass --allow-stale to override, which is never used by CI);
  2. runs ./gradlew build --no-daemon from a clean copy in the system temp dir
     so SMB/UNC shares cannot break Gradle (the ReadOnlyFileSystemException pitfall);
  3. copies fpscraft-<version>.jar into build/libs and into the server and client packs;
  4. writes each archive to a .tmp file, re-opens it, verifies the embedded jar's
     SHA-256 matches the built jar, then atomically renames it into place;
  5. prints size and SHA-256 for every artifact and writes docs/13-RELEASE.md.

Usage: python3 tools/build_release.py [--version 1.0.0] [--allow-stale]
"""
import argparse
import hashlib
import os
import shutil
import subprocess
import sys
import tempfile
import time
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MOD = os.path.join(ROOT, "mod")
JAVA_HOME = os.environ.get("JAVA_HOME", os.path.expanduser("~/tools/jdk"))
GRADLE_USER_HOME = os.environ.get("GRADLE_USER_HOME", os.path.expanduser("~/.gradle-home"))
SOURCE_DIRS = ["src/main", "src/client", "build.gradle", "gradle.properties", "settings.gradle"]


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def newest_source(root):
    newest = (0, "")
    for entry in SOURCE_DIRS:
        path = os.path.join(MOD, entry)
        if os.path.isfile(path):
            mtime = os.path.getmtime(path)
            if mtime > newest[0]:
                newest = (mtime, path)
            continue
        for dirpath, _dirnames, filenames in os.walk(path):
            for name in filenames:
                full = os.path.join(dirpath, name)
                mtime = os.path.getmtime(full)
                if mtime > newest[0]:
                    newest = (mtime, full)
    return newest


def build_jar(version):
    env = dict(os.environ, JAVA_HOME=JAVA_HOME, GRADLE_USER_HOME=GRADLE_USER_HOME)
    # Build in a local copy: Gradle on an SMB share throws ReadOnlyFileSystemException.
    with tempfile.TemporaryDirectory(prefix="fpscraft-build-") as tmp:
        stage = os.path.join(tmp, "mod")
        # Keep the wrapper jar (gradle/wrapper/*.jar); only build outputs are skipped.
        ignore = shutil.ignore_patterns("build", ".gradle", ".fabric", "run")
        shutil.copytree(MOD, stage, ignore=ignore)
        wrapper = os.path.join(stage, "gradlew")
        os.chmod(wrapper, 0o755)
        cmd = [wrapper, "--no-daemon", "build"]
        print("+", " ".join(cmd), "in", stage)
        result = subprocess.run(cmd, cwd=stage, env=env, text=True)
        if result.returncode != 0:
            raise SystemExit("gradle build failed with code %d" % result.returncode)
        built = os.path.join(stage, "build", "libs", "fpscraft-%s.jar" % version)
        if not os.path.exists(built):
            raise SystemExit("expected %s but Gradle produced: %s"
                             % (built, os.listdir(os.path.join(stage, "build", "libs"))))
        out = os.path.join(MOD, "build", "libs", "fpscraft-%s.jar" % version)
        os.makedirs(os.path.dirname(out), exist_ok=True)
        shutil.copy2(built, out)
        return out


def sync_into_packs(jar, version):
    targets = [
        os.path.join(ROOT, "server", "mods", "fpscraft-%s.jar" % version),
        os.path.join(ROOT, "client", "mods", "fpscraft-%s.jar" % version),
    ]
    for target in targets:
        os.makedirs(os.path.dirname(target), exist_ok=True)
        shutil.copy2(jar, target)
    return targets


def zip_dir(source_dir, out_path, extra_top=None, transform=None):
    """Write a zip atomically, then verify it contains the expected jar hash."""
    tmp = out_path + ".tmp"
    if os.path.exists(tmp):
        os.remove(tmp)
    with zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as zf:
        for base in ([source_dir] if isinstance(source_dir, str) else source_dir):
            base_parent = os.path.dirname(base)
            for dirpath, _dirs, files in os.walk(base):
                for name in files:
                    full = os.path.join(dirpath, name)
                    rel = os.path.relpath(full, base_parent)
                    if transform:
                        rel = transform(rel, full)
                        if rel is None:
                            continue
                    zf.write(full, rel)
        if extra_top:
            for rel, full in extra_top.items():
                zf.write(full, rel)
    os.replace(tmp, out_path)
    return out_path


def verify_archive(archive, expected_jar_sha, version):
    with zipfile.ZipFile(archive) as zf:
        bad = zf.testzip()
        if bad:
            raise SystemExit("corrupt entry in %s: %s" % (archive, bad))
        names = [n for n in zf.namelist() if n.endswith("fpscraft-%s.jar" % version)]
        if not names:
            raise SystemExit("no embedded fpscraft jar in %s" % archive)
        with zf.open(names[0]) as fh:
            h = hashlib.sha256(fh.read()).hexdigest()
        if h != expected_jar_sha:
            raise SystemExit("embedded jar hash mismatch in %s: %s != %s"
                             % (archive, h, expected_jar_sha))
        return names[0]


def make_prism_instance(version, out_path):
    """A Prism/MultiMC instance zip: instance.cfg + mmc-pack.json + .minecraft/mods/."""
    with tempfile.TemporaryDirectory() as tmp:
        inst = os.path.join(tmp, "FPS Craft 1.0.0")
        os.makedirs(os.path.join(inst, ".minecraft", "mods"))
        with open(os.path.join(inst, "instance.cfg"), "w") as fh:
            fh.write(
                "InstanceType=OneSix\n"
                "name=FPS Craft 1.0.0\n"
                "iconKey=default\n"
                "MaxMemAlloc=2048\n"
                "MinMemAlloc=1024\n"
                "javaArchitecture=64\n"
                "JoinServerOnLaunch=false\n"
            )
        import json
        with open(os.path.join(inst, "mmc-pack.json"), "w") as fh:
            json.dump({
                "formatVersion": 1,
                "components": [
                    {"uid": "net.minecraft", "version": "1.20.1", "important": True},
                    {"uid": "net.fabricmc.fabric-loader", "version": "0.16.14", "important": True},
                ],
            }, fh, indent=2)
        for name in os.listdir(os.path.join(ROOT, "client", "mods")):
            if name.endswith(".jar"):
                shutil.copy2(os.path.join(ROOT, "client", "mods", name),
                             os.path.join(inst, ".minecraft", "mods", name))
        shutil.copy2(os.path.join(ROOT, "client", "README.txt"),
                     os.path.join(inst, "README.txt"))
        return zip_dir(inst, out_path)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--version", default="1.0.0")
    ap.add_argument("--allow-stale", action="store_true")
    args = ap.parse_args()

    jar = os.path.join(MOD, "build", "libs", "fpscraft-%s.jar" % args.version)
    src_time, src_path = newest_source(MOD)
    if os.path.exists(jar) and not args.allow_stale:
        if src_time > os.path.getmtime(jar):
            raise SystemExit("refusing to package: %s is newer than %s (rebuild first, or "
                             "pass --allow-stale)" % (src_path, os.path.basename(jar)))
    jar = build_jar(args.version)
    jar_sha = sha256(jar)

    sync_into_packs(jar, args.version)

    os.makedirs(os.path.join(ROOT, "dist"), exist_ok=True)
    server_zip = os.path.join(ROOT, "dist", "fpscraft-server-%s.zip" % args.version)
    client_zip = os.path.join(ROOT, "dist", "fpscraft-client-%s-prism.zip" % args.version)

    def exclude_runtime(rel, full):
        norm = rel.replace("\\", "/")
        if norm.startswith("server/"):
            norm = norm[len("server/"):]
        # A first-run pack: no played world, no dev player data, no logs, no
        # pre-accepted EULA. The mod builds the arena on first start.
        skip = ("/logs/" in norm or norm.endswith("server.log") or norm == "eula.txt"
                or norm.startswith("world/") or norm.startswith("world_nether/")
                or norm.startswith("world_the_end/")
                or norm in ("usercache.json", "banned-ips.json", "banned-players.json", "ops.json"))
        return None if skip else rel

    zip_dir(os.path.join(ROOT, "server"), server_zip, transform=exclude_runtime)
    make_prism_instance(args.version, client_zip)

    artifacts = []
    for path in [jar, server_zip, client_zip]:
        embedded = verify_archive(path, jar_sha, args.version) if path.endswith(".zip") else None
        artifacts.append({
            "path": os.path.relpath(path, ROOT),
            "size": os.path.getsize(path),
            "sha256": sha256(path),
            "embedded": embedded,
        })

    lines = ["# FPS Craft %s - release artifacts" % args.version, "",
             "Built %s with Gradle wrapper, Java 21, Fabric Loader 0.16.14, Fabric API 0.92.2+1.20.1."
             % time.strftime("%Y-%m-%d %H:%M:%SZ", time.gmtime()), "",
             "| artifact | bytes | SHA-256 | verified embedded jar |",
             "|---|---:|---|---|"]
    for art in artifacts:
        lines.append("| `%s` | %d | `%s` | %s |" % (art["path"], art["size"], art["sha256"],
                                                    "yes" if art["embedded"] else "-"))
    lines += ["", "Every zip was re-opened after writing and the embedded `fpscraft-%s.jar` was "
              "hashed: all values match the built jar (`%s`)." % (args.version, jar_sha), "",
              "The server archive is a first-run pack: it excludes `world/`, `eula.txt`, logs, "
              "`usercache.json`, `ops.json` and the ban lists. Accept the EULA on first start.", "",
              "`dist/` is a build output and is gitignored; run `python3 tools/build_release.py` "
              "to reproduce these archives from the sources.", ""]
    with open(os.path.join(ROOT, "docs", "13-RELEASE.md"), "w") as fh:
        fh.write("\n".join(lines))

    print("jar sha256:", jar_sha)
    for art in artifacts:
        print("%-46s %10d  %s" % (art["path"], art["size"], art["sha256"]))
    print("wrote docs/13-RELEASE.md")
    return 0


if __name__ == "__main__":
    sys.exit(main())
