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

"""radar runner ..."""

import os
import shutil
import subprocess
from pathlib import Path

from radar_cli.commands.install import (
    MACOS_AGENT_LABEL,
    MACOS_AGENT_PATH,
    _install_macos_autostart,
    detect_platform,
)
from radar_cli.errors import RadarError


def _require_macos(info):
    if info["runner_kind"] != "macos":
        raise RadarError("runner autostart is currently supported only on macOS")


def _target(args):
    return Path(args.dir or (Path.home() / "radar")).expanduser().resolve()


def _launchctl():
    command = shutil.which("launchctl")
    if not command:
        raise RadarError("launchctl is not available")
    return command


def _loaded(launchctl):
    domain = f"gui/{os.getuid()}/{MACOS_AGENT_LABEL}"
    return subprocess.run([launchctl, "print", domain],
                          capture_output=True).returncode == 0


def autostart(args):
    info = detect_platform()
    _require_macos(info)
    launchctl = _launchctl()
    action = args.action

    if action == "enable":
        target = _target(args)
        if not _install_macos_autostart(info, target):
            raise RadarError("could not enable runner autostart")
        print("Runner autostart enabled.")
        return

    if action == "disable":
        subprocess.run([launchctl, "bootout",
                        f"gui/{os.getuid()}/{MACOS_AGENT_LABEL}"],
                       capture_output=True)
        MACOS_AGENT_PATH.unlink(missing_ok=True)
        print("Runner autostart disabled.")
        return

    state = "enabled" if MACOS_AGENT_PATH.is_file() and _loaded(launchctl) else "disabled"
    print(f"Runner autostart: {state}")
    print(f"Plist:            {MACOS_AGENT_PATH}")
    print(f"Runner:           {_target(args) / 'runner' / 'radar-runner'}")
