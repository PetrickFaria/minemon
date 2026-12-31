#!/usr/bin/env python3
"""Open the regional PokéC with two Minecraft clients on a local dedicated server."""

import argparse
import os
from pathlib import Path
import signal
import subprocess
from tempfile import mkdtemp
import time


def wait_for(path, process, text, timeout):
    end = time.monotonic() + timeout
    while time.monotonic() < end:
        if text in path.read_text(errors="replace"):
            return
        if process.poll() is not None:
            break
        time.sleep(2)
    raise RuntimeError(f"Expected {text!r} in {path}")


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--offline", action="store_true")
    args = cli.parse_args()
    root = Path("run-neo")
    root.mkdir(exist_ok=True)
    evidence = Path(mkdtemp(prefix="pokec-regions-tcp-", dir=root))
    print(f"Multiplayer evidence: {evidence}", flush=True)
    gradle = ["./gradlew", "--max-workers=3"]
    if args.offline:
        gradle.append("--offline")
    with (evidence / "build.log").open("w") as output:
        subprocess.run(gradle + ["classes", "downloadAssets"], check=True, stdout=output, stderr=subprocess.STDOUT)
    gradle += ["-x", "compileJava", "-x", "processResources", "-x", "downloadAssets"]

    processes = []
    def launch(name, cmd):
        work = evidence / name
        work.mkdir(exist_ok=True)
        logfile = evidence / f"{name}.log"
        with logfile.open("w") as output:
            process = subprocess.Popen(cmd + [f"-PfixtureDir={evidence.name}/{name}", "-PclientSmokeRegionsMultiplayer"],
                                       stdin=subprocess.DEVNULL, stdout=output, stderr=subprocess.STDOUT,
                                       start_new_session=True)
        processes.append(process)
        return logfile, process

    server_dir = evidence / "server"
    server_dir.mkdir()
    (server_dir / "eula.txt").write_text("eula=true\n")
    (server_dir / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=26587\nonline-mode=false\nenforce-secure-profile=false\n"
        "level-type=minecraft:flat\nspawn-protection=0\nview-distance=3\nsimulation-distance=3\n"
    )
    try:
        server_log, server = launch("server", gradle + ["runServer"])
        wait_for(server_log, server, 'For help, type "help"', 240)
        clients = []
        for name in ("MinemonRed", "MinemonBlue"):
            directory = evidence / name
            directory.mkdir()
            (directory / "options.txt").write_text(
                "onboardAccessibility:false\nrenderDistance:3\nenableVsync:false\nmaxFps:35\n"
            )
            log, client = launch(name, ["xvfb-run", "-a", *gradle, "runClient", "-PclientSmokeTest",
                                        "-PclientSmokeRegions", f"-PregionalSmokePlayer={name}"])
            clients.append((name, log, client))
            wait_for(server_log, client, f"{name} joined the game", 240)
        for name, log, client in clients:
            wait_for(log, client, f"PASS POKEC REGIONS MULTIPLAYER: {name}", 300)
            print(next(line for line in log.read_text().splitlines() if "PASS POKEC REGIONS MULTIPLAYER" in line))
            if client.wait(timeout=30) != 0:
                raise RuntimeError(f"Minecraft client failed after running the check. See {log}")
    finally:
        for process in reversed(processes):
            if process.poll() is None:
                try:
                    os.killpg(process.pid, signal.SIGTERM)
                except ProcessLookupError:
                    pass


if __name__ == "__main__":
    main()
