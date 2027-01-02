# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

"""Platform detection and installer helpers for the radar CLI."""

import os
import platform
import plistlib
import re
import shutil
import socket
import subprocess
import tarfile
import tempfile
import time
import urllib.error
import urllib.request
from pathlib import Path

from radar_cli import config
from radar_cli.errors import RadarError
from radar_cli.http import CLIENT, url as api_url
from radar_cli.version import __version__

REPOSITORY = "ecosystem-radar/radar"
VERSION_RE = re.compile(r"^[0-9]+\.[0-9]+\.[0-9]+$")


def _run(command, cwd=None):
    print("+ " + " ".join(str(part) for part in command))
    result = subprocess.run(command, cwd=cwd)
    if result.returncode != 0:
        raise RadarError(f"command failed with exit code {result.returncode}: {command[0]}")


def _sudo(command):
    if os.geteuid() == 0:
        return command
    if not shutil.which("sudo"):
        raise RadarError("sudo is required to install the runner package")
    return ["sudo", *command]


def _release_version(args):
    version = args.version or __version__
    if version == "0.0.0":
        raise RadarError("CLI version is unknown; pass --version X.Y.Z")
    if not VERSION_RE.fullmatch(version):
        raise RadarError(f"invalid release version: {version}")
    return version


def _linux_release():
    path = Path("/etc/os-release")
    if not path.is_file():
        return "", "", ""
    values = {}
    for line in path.read_text().splitlines():
        if "=" not in line:
            continue
        key, value = line.split("=", 1)
        values[key] = value.strip().strip('"')
    return values.get("ID", "").lower(), values.get("VERSION_ID", ""), values.get("PRETTY_NAME", "")


def _architecture():
    machine = platform.machine().lower()
    if machine in {"x86_64", "amd64"}:
        return "x86_64"
    if machine in {"aarch64", "arm64"}:
        return "arm64"
    return machine or "unknown"


def detect_platform():
    system = platform.system()
    architecture = _architecture()
    info = {
        "system": system,
        "architecture": architecture,
        "distro_id": "",
        "distro_version": "",
        "pretty": "",
        "runner_kind": "",
        "runner_problem": "",
    }
    if system == "Linux":
        distro_id, version, pretty = _linux_release()
        info.update(distro_id=distro_id, distro_version=version, pretty=pretty or system)
        if distro_id in {"debian", "ubuntu"}:
            info["runner_kind"] = "deb"
            try:
                major = int(version.split(".", 1)[0])
            except ValueError:
                major = 0
            minimum = 24 if distro_id == "ubuntu" else 12
            if major and major < minimum:
                info["runner_problem"] = (
                    f"{distro_id} {version} is too old for the Debian 12 runner package; "
                    f"use {distro_id} {minimum}+"
                )
        elif distro_id in {"rhel", "rocky", "almalinux", "centos", "fedora"}:
            info["runner_kind"] = "rpm"
            try:
                major = int(version.split(".", 1)[0])
            except ValueError:
                major = 0
            if major and major < 9:
                info["runner_problem"] = f"{distro_id} {version} is too old for the Rocky 9 runner package"
        else:
            info["runner_problem"] = f"unsupported Linux distribution: {distro_id or 'unknown'}"
    elif system == "Darwin":
        info["pretty"] = f"macOS {platform.mac_ver()[0]}"
        info["runner_kind"] = "macos"
    elif system == "Windows":
        info["pretty"] = platform.platform()
        info["runner_problem"] = "the packaged runner is not available for Windows"
    else:
        info["pretty"] = f"{system} {platform.release()}"
        info["runner_problem"] = f"unsupported operating system: {system}"
    if architecture != "x86_64" and info["runner_kind"] in {"deb", "rpm"}:
        info["runner_problem"] = f"the packaged runner is x86_64-only; detected {architecture}"
    return info


def print_platform(info):
    print(f"OS:           {info['pretty']}")
    print(f"Architecture: {info['architecture']}")
    if info["runner_kind"]:
        print(f"Runner:       {info['runner_kind']}")
    else:
        print("Runner:       unavailable")
    if info["runner_problem"]:
        print(f"Runner note:  {info['runner_problem']}")


def _asset_name(version, info):
    artifact_version = version.replace(".", "_")
    if info["runner_kind"] == "deb":
        return f"radar-runner-{artifact_version}_debian_12_amd64.deb"
    if info["runner_kind"] == "rpm":
        return f"radar-runner-{artifact_version}_rocky_9_amd64.rpm"
    if info["runner_kind"] == "macos":
        arch = "arm64" if info["architecture"] == "arm64" else "x86_64"
        return f"radar-runner-{version}-macos-{arch}.tar.gz"
    return ""


def _download(url, destination):
    print(f"Downloading {url}")
    request = urllib.request.Request(url, headers={"User-Agent": "radar-cli"})
    try:
        with urllib.request.urlopen(request) as response, open(destination, "wb") as output:
            shutil.copyfileobj(response, output)
    except Exception as error:
        destination.unlink(missing_ok=True)
        raise RadarError(f"download failed: {url}: {error}") from error
    print(f"Saved {destination} ({destination.stat().st_size} bytes)")
    return destination


def _extract_archive(archive, target):
    target = target.resolve()
    if target.exists() and any(target.iterdir()):
        raise RadarError(f"target directory is not empty: {target}")
    target.mkdir(parents=True, exist_ok=True)
    with tarfile.open(archive, "r:gz") as source:
        members = source.getmembers()
        prefix = members[0].name.split("/", 1)[0] if members else ""
        for member in members:
            relative = member.name[len(prefix):].lstrip("/") if prefix else member.name
            if not relative:
                continue
            destination = (target / relative).resolve()
            if target not in destination.parents and destination != target:
                raise RadarError(f"unsafe archive path: {member.name}")
            if member.isdir():
                destination.mkdir(parents=True, exist_ok=True)
                os.chmod(destination, member.mode)
            elif member.isfile():
                destination.parent.mkdir(parents=True, exist_ok=True)
                with source.extractfile(member) as content, open(destination, "wb") as output:
                    shutil.copyfileobj(content, output)
                os.chmod(destination, member.mode)
            elif member.issym():
                raise RadarError(f"archive contains a symlink: {member.name}")
    return target


def _install_runner(info, version, dry_run, target, force=False):
    if not info["runner_kind"]:
        raise RadarError(info["runner_problem"] or "runner is not available for this platform")
    if info["runner_problem"] and info["runner_kind"] in {"deb", "rpm"}:
        raise RadarError(info["runner_problem"])
    if info["runner_kind"] == "macos":
        target = target / "runner"
        asset = _asset_name(version, info)
        url = f"https://github.com/{REPOSITORY}/releases/download/v{version}/{asset}"
        if dry_run:
            print(f"Would download {url}")
            print(f"Would extract the self-contained runner into {target}")
            return
        if target.exists() and any(target.iterdir()):
            if force:
                shutil.rmtree(target)
            elif not (target / "radar-runner").is_file():
                raise RadarError(f"target directory is not empty: {target}; pass --force")
        if not (target / "radar-runner").is_file():
            with tempfile.TemporaryDirectory(prefix="radar-runner-") as temporary:
                package = _download(url, Path(temporary) / asset)
                _extract_archive(package, target)
        print(f"Runner installed in {target}")
        print(f"Run: RADAR_RUNNER_ID=<id> {target / 'radar-runner'}")
        return

    asset = _asset_name(version, info)
    url = f"https://github.com/{REPOSITORY}/releases/download/v{version}/{asset}"
    if dry_run:
        print(f"Would download {url}")
        if info["runner_kind"] == "deb":
            print("Would install with: sudo apt-get install -y <package>")
        else:
            print("Would install with: sudo dnf install -y <package>")
        return
    with tempfile.TemporaryDirectory(prefix="radar-runner-") as temporary:
        package = _download(url, Path(temporary) / asset)
        if info["runner_kind"] == "deb":
            installer = "apt-get" if shutil.which("apt-get") else "dpkg"
            command = [installer, "-i", str(package)] if installer == "dpkg" else [installer, "install", "-y", str(package)]
        else:
            installer = "dnf" if shutil.which("dnf") else "rpm"
            command = [installer, "install", "-y", str(package)] if installer == "dnf" else [installer, "-Uvh", str(package)]
        _run(_sudo(command))
    print("Runner installed. Configure /etc/radar-runner/radar-runner.env before starting it.")


def _install_central(version, target, force, dry_run):
    target = target / "central"
    if not shutil.which("docker"):
        raise RadarError("Docker is required for central; install Docker Engine with Compose v2")
    probe = subprocess.run(["docker", "compose", "version"], capture_output=True)
    if probe.returncode != 0:
        raise RadarError("Docker Compose v2 is required for central")
    compose_url = (
        f"https://github.com/{REPOSITORY}/releases/download/v{version}/docker-compose.release.yml"
    )
    if dry_run:
        print(f"Would download {compose_url} into {target / 'docker-compose.yml'}")
        print(f"Would run: docker compose up -d (in {target})")
        return
    target.mkdir(parents=True, exist_ok=True)
    compose = target / "docker-compose.yml"
    with tempfile.TemporaryDirectory(prefix="radar-compose-") as temporary:
        downloaded = _download(compose_url, Path(temporary) / "docker-compose.yml")
        shutil.move(str(downloaded), compose)
    _run(["docker", "compose", "up", "-d"], cwd=target)
    print(f"Central installed in {target}; open http://localhost:8092")


def _wait_for_central(timeout=120):
    target = api_url(config.CORE_URL, "/api/auth/status")
    print(f"Waiting for central at {config.CORE_URL} ...")
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        try:
            with urllib.request.urlopen(target, timeout=3) as response:
                if response.status == 200:
                    return
        except (urllib.error.URLError, TimeoutError, OSError):
            pass
        time.sleep(2)
    raise RadarError(f"central did not become ready at {config.CORE_URL}")


def _register_runner():
    try:
        result = CLIENT.post(api_url(config.CORE_URL, "/api/runners"), {
            "name": "local-runner",
            "type": "docker-mac",
        })
    except RadarError as error:
        raise RadarError(f"cannot register runner with central: {error}") from error
    if not result.get("id"):
        raise RadarError("central returned an invalid runner registration")
    return result


def _write_runner_config(runner):
    home = Path.home() / ".radar" / "runner"
    path = home / "config.yaml"
    if path.exists():
        print(f"Existing runner config kept: {path}")
        return
    home.mkdir(parents=True, exist_ok=True)
    cache = home / "cache"
    temp = home / "tmp"
    grounds = home / "ground"
    projects = home / "projects"
    path.write_text(
        "central:\n"
        f"  url: {config.CORE_URL}\n"
        "hub:\n"
        f"  url: {os.getenv('RADAR_HUB_URL', 'http://localhost:8098')}\n"
        "runner:\n"
        f"  id: {runner['id']}\n"
        "  type: docker-mac\n"
        "  name: local-runner\n"
        f"cache: {cache}\n"
        f"temp: {temp}\n"
        f"grounds: {grounds}\n"
        f"projects: {projects}\n"
        "server:\n"
        "  port: 8091\n"
        "ci:\n"
        "  pollTimeoutSeconds: 600\n"
    )
    print(f"Runner config: {path}")


MACOS_AGENT_LABEL = "com.radar.runner"
MACOS_AGENT_PATH = Path.home() / "Library" / "LaunchAgents" / f"{MACOS_AGENT_LABEL}.plist"
MACOS_RUNNER_LOG = Path.home() / ".radar" / "runner" / "runner.log"


def _install_macos_autostart(info, target):
    if info["runner_kind"] != "macos":
        return False
    launchctl = shutil.which("launchctl")
    if not launchctl:
        print("Autostart not configured: launchctl is not available")
        return False
    binary = target / "runner" / "radar-runner"
    if not binary.is_file():
        print(f"Autostart not configured: runner not found at {binary}")
        return False
    MACOS_RUNNER_LOG.parent.mkdir(parents=True, exist_ok=True)
    plist = {
        "Label": MACOS_AGENT_LABEL,
        "ProgramArguments": [str(binary)],
        "WorkingDirectory": str(target / "runner"),
        "RunAtLoad": True,
        "KeepAlive": True,
        "StandardOutPath": str(MACOS_RUNNER_LOG),
        "StandardErrorPath": str(MACOS_RUNNER_LOG),
        "ThrottleInterval": 10,
        "EnvironmentVariables": {
            "PATH": "/usr/local/bin:/opt/homebrew/bin:/Applications/Docker.app/Contents/Resources/bin:/usr/bin:/bin:/usr/sbin:/sbin",
        },
    }
    MACOS_AGENT_PATH.parent.mkdir(parents=True, exist_ok=True)
    with open(MACOS_AGENT_PATH, "wb") as handle:
        plistlib.dump(plist, handle)
    uid = os.getuid()
    domain = f"gui/{uid}"
    subprocess.run([launchctl, "bootout", f"{domain}/{MACOS_AGENT_LABEL}"],
                   capture_output=True)
    loaded = subprocess.run([launchctl, "bootstrap", domain, str(MACOS_AGENT_PATH)],
                            capture_output=True, text=True)
    if loaded.returncode != 0:
        print(f"Autostart not loaded: {loaded.stderr.strip() or 'launchctl bootstrap failed'}")
        return False
    subprocess.run([launchctl, "kickstart", "-k", f"{domain}/{MACOS_AGENT_LABEL}"],
                   capture_output=True)
    print(f"Autostart enabled: {MACOS_AGENT_PATH}")
    return True


def _runner_binary(info, target):
    if info["runner_kind"] == "macos":
        return target / "runner" / "radar-runner"
    return Path("/usr/bin/radar-runner")


def _port_open(port=8091):
    try:
        with socket.create_connection(("127.0.0.1", port), timeout=1):
            return True
    except OSError:
        return False


def _start_runner(info, target):
    binary = _runner_binary(info, target)
    if not binary.is_file():
        raise RadarError(f"runner executable not found: {binary}")
    if info["runner_kind"] == "macos" and _install_macos_autostart(info, target):
        return None, MACOS_RUNNER_LOG
    home = Path.home() / ".radar" / "runner"
    log_path = home / "install.log"
    home.mkdir(parents=True, exist_ok=True)
    # Settings come from ~/.radar/runner/config.yaml. Any inherited RADAR_*
    # environment variables remain explicit user overrides.
    with open(log_path, "ab") as log:
        process = subprocess.Popen(
            [str(binary)], stdout=log, stderr=subprocess.STDOUT,
            start_new_session=True)
    print(f"Runner started in background (log: {log_path})")
    return process, log_path


def _wait_for_runner(runner_id, process, log_path, timeout=120):
    deadline = time.monotonic() + timeout
    print("Waiting for runner to connect ...")
    while time.monotonic() < deadline:
        if process is not None and process.poll() is not None:
            tail = ""
            if log_path.is_file():
                tail = "\n".join(log_path.read_text(errors="replace").splitlines()[-12:])
            raise RadarError(f"runner exited before connecting (see {log_path})\n{tail}")
        try:
            runners = CLIENT.get(api_url(config.CORE_URL, "/api/runners"))
            for item in runners:
                if item.get("id") == runner_id and item.get("status") == "ATTACHED":
                    return
        except (RadarError, urllib.error.URLError, TimeoutError, OSError):
            pass
        time.sleep(2)
    raise RadarError(f"runner did not connect within {timeout}s (see {log_path})")


def _assign_bundled_projects(runner_id):
    try:
        projects = CLIENT.get(api_url(config.CORE_URL, "/api/projects"))
    except RadarError as error:
        raise RadarError(f"cannot list projects to assign the runner: {error}") from error
    assigned = []
    for name in ("hello-world", "radar-project"):
        project = next((item for item in projects if item.get("name") == name), None)
        if project is None:
            continue
        target = api_url(config.CORE_URL, f"/api/projects/{project['id']}/runner")
        CLIENT.put(target, {"runnerId": runner_id})
        assigned.append(name)
    if assigned:
        print(f"Assigned local runner to {', '.join(assigned)}.")


def _connect_runner(info, target):
    _wait_for_central()
    if _port_open():
        raise RadarError(
            "runner port 8091 is already in use; stop the existing runner before "
            "installing a new one")
    runner = _register_runner()
    _write_runner_config(runner)
    process, log_path = _start_runner(info, target)
    _wait_for_runner(runner["id"], process, log_path)
    _assign_bundled_projects(runner["id"])
    print(f"Runner {runner['id']} connected.")
    print("Installation complete. Open http://localhost:8092")


def run(args):
    info = detect_platform()
    print_platform(info)
    components = list(args.components or [])
    if "all" in components:
        components = ["runner", "central"]
    if args.check or not components:
        if not components:
            print("Usage: radar install runner central")
        return
    version = _release_version(args)
    print(f"Release:      {version}")
    target = Path(args.dir or (Path.home() / "radar")).expanduser().resolve()
    for component in components:
        if component == "runner":
            _install_runner(info, version, args.dry_run, target, args.force)
        elif component == "central":
            _install_central(version, target, args.force, args.dry_run)
        else:
            raise RadarError(f"unknown component: {component}")
    if "runner" in components and "central" not in components:
        if args.dry_run:
            print("Would configure the runner to start at login.")
        elif info["runner_kind"] == "macos":
            _install_macos_autostart(info, target)
    if {"runner", "central"}.issubset(set(components)):
        if args.dry_run:
            print("Would register a runner and start it.")
        else:
            _connect_runner(info, target)
