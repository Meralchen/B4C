#!/usr/bin/env python3
"""Boot a built server pack once and fail unless the world finishes loading.

This is the release gate: it proves the jars in fpscraft-<v>-server.zip actually
start together (C2ME, ServerCore, Lithium, ModernFix, Krypton, ...), not just
that they download. The pack is unzipped into a temp folder, eula is accepted,
the Fabric launcher is fetched from meta.fabricmc.net, and the process must log
"Done (" within the timeout.

Usage: python3 tools/smoke_server.py dist/fpscraft-1.0.0-server.zip [--timeout 420]
"""
import argparse
import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.request
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PINS = os.path.join(ROOT, "modpack", "pins.json")


def java_binary():
    home = os.environ.get("JAVA_HOME")
    if home:
        candidate = os.path.join(home, "bin", "java")
        if os.path.exists(candidate):
            return candidate
    return "java"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("archive")
    ap.add_argument("--timeout", type=int, default=420)
    ap.add_argument("--memory", default="1536M")
    ap.add_argument("--port", default="25599", help="port for the throwaway server")
    args = ap.parse_args()

    pins = json.load(open(PINS))
    work = tempfile.mkdtemp(prefix="fpscraft-smoke-")
    log_path = os.path.join(work, "smoke.log")
    try:
        with zipfile.ZipFile(args.archive) as zf:
            bad = [n for n in zf.namelist() if n.startswith("/") or ".." in n.split("/")]
            if bad:
                raise SystemExit("refusing unsafe paths in %s: %s" % (args.archive, bad))
            zf.extractall(work)
        with open(os.path.join(work, "eula.txt"), "w") as fh:
            fh.write("eula=true\n")
        props = os.path.join(work, "server.properties")
        with open(props, "a") as fh:
            fh.write("\nserver-port=%s\n" % args.port)

        launcher = os.path.join(work, "fabric-server-launch.jar")
        url = ("https://meta.fabricmc.net/v2/versions/loader/%s/%s/1.0.1/server/jar"
               % (pins["minecraft"], pins["fabric_loader"]))
        print("fetching %s" % url)
        with urllib.request.urlopen(url, timeout=120) as res, open(launcher, "wb") as fh:
            shutil.copyfileobj(res, fh)

        cmd = [java_binary(), "-Xms" + args.memory, "-Xmx" + args.memory,
               "-XX:+UseG1GC", "-XX:+ParallelRefProcEnabled",
               "-jar", "fabric-server-launch.jar", "nogui"]
        print("starting: " + " ".join(cmd))
        log = open(log_path, "w")
        proc = subprocess.Popen(cmd, cwd=work, stdin=subprocess.PIPE,
                                stdout=log, stderr=subprocess.STDOUT, text=True)
        deadline = time.time() + args.timeout
        ok = False
        lines = 0
        while time.time() < deadline:
            if proc.poll() is not None:
                break
            time.sleep(2)
            with open(log_path, "r", errors="replace") as fh:
                text = fh.read()
            lines = text.count("\n")
            if "Done (" in text:
                ok = True
                break
            if "Failed to start the minecraft server" in text or "Incompatible mod set" in text:
                break

        if ok:
            print("server reached Done after %d log lines" % lines)
            try:
                proc.stdin.write("stop\n")
                proc.stdin.flush()
            except (BrokenPipeError, ValueError):
                pass
            try:
                proc.wait(timeout=120)
            except subprocess.TimeoutExpired:
                proc.terminate()
                proc.wait(timeout=60)
        else:
            if proc.poll() is None:
                proc.terminate()
                try:
                    proc.wait(timeout=30)
                except subprocess.TimeoutExpired:
                    proc.kill()
            with open(log_path, "r", errors="replace") as fh:
                tail = fh.read().splitlines()[-120:]
            print("---- server log tail ----")
            print("\n".join(tail))
            raise SystemExit("server pack did not reach Done within %ds" % args.timeout)

        with open(log_path, "r", errors="replace") as fh:
            text = fh.read()
        loaded = [ln for ln in text.splitlines() if "Loading" in ln and "mods" in ln]
        errors = [ln for ln in text.splitlines() if ln.startswith("ERROR") or "ERROR]" in ln]
        print("mods line: %s" % (loaded[-1] if loaded else "n/a"))
        print("errors in log: %d" % len(errors))
        for line in errors[:10]:
            print("  " + line)
        return 0
    finally:
        shutil.rmtree(work, ignore_errors=True)


if __name__ == "__main__":
    sys.exit(main())
