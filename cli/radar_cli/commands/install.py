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
import re
import shutil
import subprocess
import tarfile
import tempfile
import urllib.request
from pathlib import Path

from radar_cli.errors import RadarError
from radar_cli.version import __version__

REPOSITORY = "rikard-berg/ecosystem-radar"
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
        info["runner_kind"] = "source"
        info["runner_problem"] = "macOS uses the source runner; Java 21 is required"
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
            elif member.isfile():
                destination.parent.mkdir(parents=True, exist_ok=True)
                with source.extractfile(member) as content, open(destination, "wb") as output:
                    shutil.copyfileobj(content, output)
            elif member.issym():
                raise RadarError(f"archive contains a symlink: {member.name}")
    return target


def _ensure_source(version, target, force):
    if target in {Path("/"), Path.home()}:
        raise RadarError(f"refusing to install into {target}")
    if target.exists() and any(target.iterdir()):
        if not force:
            raise RadarError(f"target directory is not empty: {target}; pass --force to replace it")
        shutil.rmtree(target)
    target.parent.mkdir(parents=True, exist_ok=True)
    archive = target.parent / f"ecosystem-radar-{version}.tar.gz"
    url = f"https://github.com/{REPOSITORY}/archive/refs/tags/v{version}.tar.gz"
    _download(url, archive)
    try:
        return _extract_archive(archive, target)
    finally:
        archive.unlink(missing_ok=True)


def _java_binary():
    candidates = []
    java_home = os.getenv("JAVA_HOME")
    if java_home:
        candidates.append(Path(java_home) / "bin" / "java")
    found = shutil.which("java")
    if found:
        candidates.append(Path(found))
    if shutil.which("brew"):
        result = subprocess.run(["brew", "--prefix", "openjdk@21"], capture_output=True, text=True)
        if result.returncode == 0:
            candidates.append(Path(result.stdout.strip()) / "bin" / "java")
    for candidate in candidates:
        if candidate.is_file():
            return candidate
    return None


def _install_runner(info, version, dry_run, target, force=False):
    if not info["runner_kind"]:
        raise RadarError(info["runner_problem"] or "runner is not available for this platform")
    if info["runner_problem"] and info["runner_kind"] in {"deb", "rpm"}:
        raise RadarError(info["runner_problem"])
    if info["runner_kind"] == "source":
        target = target / "runner-source"
        if dry_run:
            print(f"Would download source v{version} into {target}")
            print("Then install Java 21 and run ./start-runner.sh with a runner id.")
            return
        if force or not _source_ready(target):
            _ensure_source(version, target, force)
        java = _java_binary()
        if not java:
            raise RadarError("Java 21 is required; install it with: brew install openjdk@21")
        output = subprocess.run([str(java), "-version"], capture_output=True, text=True).stderr
        if "21." not in output:
            raise RadarError("Java 21 is required; install it with: brew install openjdk@21")
        print(f"Source runner installed in {target}")
        print(f"Run: cd {target} && ./start-runner.sh --runner-id=<id> --central-url=http://localhost:8090")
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


def _source_ready(target):
    return (target / "docker" / "docker-compose.yml").is_file() and (target / "settings.gradle.kts").is_file()


def _compose_ready(target):
    return (target / "docker-compose.yml").is_file()


def _install_central(version, target, force, dry_run):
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
    if force or not _compose_ready(target):
        _download(compose_url, compose)
    _run(["docker", "compose", "up", "-d"], cwd=target)
    print(f"Central installed in {target}; open http://localhost:8092")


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
    target = Path(args.dir or (Path.cwd() / "radar")).expanduser().resolve()
    for component in components:
        if component == "runner":
            _install_runner(info, version, args.dry_run, target, args.force)
        elif component == "central":
            _install_central(version, target, args.force, args.dry_run)
        else:
            raise RadarError(f"unknown component: {component}")
