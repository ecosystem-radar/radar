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

"""Endpoints, folders and defaults resolved from the environment."""

import os
from pathlib import Path

PACKAGE_DIR = Path(__file__).resolve().parent
CLI_DIR = PACKAGE_DIR.parent
ROOT = CLI_DIR.parent

TESTS_URL = os.getenv("RADAR_TESTS_URL", "http://localhost:8092/tests-api")
ECOSYSTEM_URL = os.getenv("RADAR_ECOSYSTEM_URL", "http://localhost:8092/launcher-api")
CORE_URL = os.getenv("RADAR_CORE_URL", "http://localhost:8090")

WORKSPACE = Path(os.getenv("RADAR_WORKSPACE", Path.cwd()))
EMAIL = os.getenv("RADAR_USER_EMAIL", "")
PROJECT_ID = os.getenv("RADAR_PROJECT_ID", "00000000-0000-0000-0000-000000000001")

TEMPLATES = PACKAGE_DIR / "templates" / "project-init"


def ci_poll_timeout_seconds():
    """Polling timeout for CI runs, configurable in ~/.radar/runner/config.yaml."""
    override = os.getenv("RADAR_CI_POLL_TIMEOUT_SECONDS")
    if override:
        try:
            return max(1, int(override))
        except ValueError:
            pass
    home = Path(os.getenv("RADAR_RUNNER_HOME", str(Path.home() / ".radar" / "runner"))).expanduser()
    path = home / "config.yaml"
    try:
        text = path.read_text()
    except OSError:
        return 600
    in_ci = False
    for raw in text.splitlines():
        if not raw.strip() or raw.lstrip().startswith("#"):
            continue
        if not raw.startswith((" ", "\t")):
            in_ci = raw.strip() == "ci:"
            continue
        if not in_ci:
            continue
        key, sep, value = raw.strip().partition(":")
        if sep and key.strip() == "pollTimeoutSeconds":
            try:
                return max(1, int(value.strip().strip("\"'")))
            except ValueError:
                return 600
    return 600
