"""Local WSL build, Windows checks and isolated development client."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import time
import os
import uuid
import zipfile

HERE = Path.cwd()
STATE = HERE / "build/dev"
VERSION = next(line.split("=", 1)[1] for line in Path("runelite-plugin.properties").read_text().splitlines()
               if line.startswith("version="))
JAR = HERE / f"build/libs/character-export-{VERSION}-all.jar"


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def save(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    temp = path.with_suffix(f".{os.getpid()}.tmp")
    temp.write_text(json.dumps(value, indent=2) + "\n")
    temp.replace(path)


def output(*args):
    return subprocess.check_output(args, text=True).strip()


def powershell(*args):
    return ["powershell.exe", "-NoProfile", "-NonInteractive", *args]


def windows_root():
    profile = output(*powershell("-Command", "[Console]::WriteLine($env:USERPROFILE)"))
    if not profile or "\n" in profile:
        raise RuntimeError("Could not resolve the Windows user profile.")
    root = Path(output("wslpath", "-u", profile)) / "character-export-dev-1.0"
    if not root.is_absolute() or not root.parent.is_dir():
        raise RuntimeError("Windows user directory unavailable.")
    return root


def script(path, *args):
    return powershell("-File", output("wslpath", "-w", str(path)), *args)


def build():
    subprocess.run(["./gradlew", "--offline", "--no-daemon", "build", "shadowJar", "holdingsPreview"],
                   check=True)
    with zipfile.ZipFile(JAR) as jar:
        props = jar.read("net/runelite/client/runelite.properties").decode("latin1")
        client = next(line.split("=", 1)[1] for line in props.splitlines() if line.startswith("runelite.version="))
    info = dict(version=VERSION, client=client, sha256=digest(JAR))
    print(f"[PASS] Character Export {VERSION} / RuneLite {client} / {info['sha256'][:12]}", flush=True)
    return info


def stage(root, info):
    directory = root / "builds" / info["sha256"]
    directory.mkdir(parents=True, exist_ok=True)
    target = directory / "client.jar"
    if not target.exists() or digest(target) != info["sha256"]:
        temp = target.with_suffix(".part")
        shutil.copyfile(JAR, temp)
        if digest(temp) != info["sha256"]:
            raise RuntimeError("Windows artifact verification failed")
        temp.replace(target)
    for name in ("Run-Dev.ps1", "Test-Holdings.ps1"):
        shutil.copyfile(HERE / "windows" / name, directory / name)
    return directory


def offline():
    info = build()
    for args in (["-m", "unittest", "discover", "-s", "examples"],
                 ["-m", "unittest", "discover", "-s", "harness"],
                 ["examples/check_preview.py"]):
        subprocess.run([sys.executable, "-B", *args], check=True)
    return info


def check(root):
    info = offline()
    folder = stage(root, info)
    subprocess.run(script(folder / "Test-Holdings.ps1", "-JarPath", str("client.jar")), check=True)
    info["checked"] = time.time()
    save(STATE / "checked.json", info)
    print("[PASS] Offline checks on WSL and Windows")
    return info


def running(pid):
    return output(*powershell("-Command", f"$p=Get-Process -Id {int(pid)} -ErrorAction SilentlyContinue; "
                             "if ($p.ProcessName -in 'java','javaw') { 'running' }; exit 0")) == "running"


def launch(root):
    pidfile = root / "client.pid"
    if pidfile.exists() and running(int(pidfile.read_text().strip())):
        raise RuntimeError("Developer client already running. Use ./dev watch or close it before relaunching.")
    info = check(root)
    run = str(uuid.uuid4())
    work = root / "logs" / run
    work.mkdir(parents=True)
    exports = root / "home/.runelite/character-exporter"
    prior = []
    for file in exports.glob("*/holdings.json"):
        try:
            prior.append(json.loads(file.read_text(encoding="utf-8"))["login_id"])
        except (KeyError, ValueError, OSError):
            continue
    info.update(run=run, started=time.time(), prior=prior)
    folder = root / "builds" / info["sha256"]
    # A Windows GUI child can keep WSL's console pipe open until the user exits.
    # Wait for the run-specific PID file rather than EOF on PowerShell stdout.
    command = script(folder / "Run-Dev.ps1", "-Run", run, "-Digest", info["sha256"])
    with (work / "launcher.log").open("wb") as log:
        launcher = subprocess.Popen(command, stdin=subprocess.DEVNULL, stdout=log, stderr=subprocess.STDOUT)
    for _ in range(100):
        pidfile = work / "client.pid"
        if pidfile.exists() and pidfile.read_text().strip().isdigit():
            break
        if launcher.poll() is not None:
            raise RuntimeError(f"Launcher exited without a process. See {work}/launcher.log")
        time.sleep(0.2)
    else:
        raise RuntimeError(f"No Windows PID after 20 seconds. See {work}/launcher.log")
    pid = int(pidfile.read_text())
    info["pid"] = pid
    save(STATE / "latest.json", info)
    print(f"[PASS] Started Windows developer process {pid}. Logs in {work}", flush=True)
    from .monitor import watch
    return watch(root, info, startup=True)


def main():
    parser = argparse.ArgumentParser(prog="./dev", description=__doc__)
    commands = parser.add_subparsers(dest="action", required=True)
    commands.add_parser("check", help="Build and run offline tests on both systems")
    commands.add_parser("launch", help="Check and launch a private Windows dev client")
    live = commands.add_parser("watch", help="Follow the current dev session")
    live.add_argument("--once", action="store_true", help="Inspect once and exit")
    commands.add_parser("verify", help="Repeat offline checks and verify live evidence for this exact build")
    review = commands.add_parser("review", help="Check all nine optional exports for this developer login")
    review.add_argument("--defaults", action="store_true", help="Check that all nine switches are off")
    commands.add_parser("overview", help="Check the current developer account overview and file revisions")
    commands.add_parser("logout-test", help="Replay instant logout against fictional data in WSL")
    commands.add_parser("offline", help="Run local checks without Windows or a game client")
    health = commands.add_parser("diagnose", help="Print aggregate file health without account details")
    health.add_argument("folder")
    health.add_argument("--task-folder")
    readers = commands.add_parser("readers", help="Test fictional snapshots in four languages offline")
    readers.add_argument("--portable", action="store_true", help="Run Python and JavaScript only")
    args = parser.parse_args()
    if args.action == "diagnose":
        from examples.diagnostics import main as diagnose
        return diagnose(args.folder, args.task_folder)
    if args.action == "offline":
        offline()
        return 0
    if args.action == "readers":
        command = [sys.executable, "-B", "examples/check_readers.py"]
        return subprocess.call(command + (["--portable"] if args.portable else []))
    if args.action == "logout-test":
        subprocess.run(["./gradlew", "--offline", "--no-daemon", "test", "--rerun-tasks",
                        "--tests", "*.HoldingsIntegrationTest.*Logout*"], check=True)
        print("[PASS] Instant logout replay with fictional data. No client input.")
        return 0
    root = windows_root()
    if args.action == "launch":
        return launch(root)
    if args.action == "check":
        check(root)
        return 0
    result = check(root) if args.action == "verify" else None
    path = STATE / "latest.json"
    if not path.exists():
        print("[WAIT] No tracked developer launch. Run ./dev launch.")
        return 2
    info = json.loads(path.read_text())
    if args.action == "review":
        if not JAR.exists() or digest(JAR) != info["sha256"]:
            print("[WAIT] Current build does not match the tracked developer launch.")
            return 2
        from .overview import check_overview
        return check_overview(root, info, "defaults" if args.defaults else "enabled")
    if args.action == "overview":
        from .overview import check_overview
        return check_overview(root, info)
    if result and result["sha256"] != info["sha256"]:
        print("[WAIT] Build changed. Launch this build before live verification.")
        return 2
    from .monitor import watch
    return watch(root, info, once=result is not None or args.once, verify=result is not None)


if __name__ == "__main__":
    try:
        sys.exit(main())
    except KeyboardInterrupt:
        print("Stopped monitoring. Any running RuneLite client is unchanged.")
        sys.exit(130)
    except (OSError, ValueError, RuntimeError, subprocess.CalledProcessError) as exc:
        print(f"[FAIL] {exc}", file=sys.stderr)
        sys.exit(1)
