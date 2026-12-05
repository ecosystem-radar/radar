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

CLI_DIR = Path(__file__).resolve().parent.parent
ROOT = CLI_DIR.parent

TESTS_URL = os.getenv("RADAR_TESTS_URL", "http://localhost:8094")
ECOSYSTEM_URL = os.getenv("RADAR_ECOSYSTEM_URL", "http://localhost:8093")
DOCKER_URL = os.getenv("RADAR_ORCHESTRATOR_URL",
                             os.getenv("RADAR_DOCKER_CONSOLE_URL", "http://localhost:8095"))
CORE_URL = os.getenv("RADAR_CORE_URL", "http://localhost:8090")

PROJECTS_DIR = Path(os.getenv("RADAR_PROJECTS_DIRECTORY", ROOT / "projects"))
ATTACHED_DIR = os.getenv("RADAR_ATTACHED_PROJECTS_DIRECTORY", "/attached-projects")
COMPOSE_DIR = Path(os.getenv("RADAR_COMPOSE_DIRECTORY", ROOT / "docker"))
COMPOSE_OVERRIDE = os.getenv("RADAR_COMPOSE_OVERRIDE_FILE", "docker-compose.override.yml")
WORKSPACE = Path(os.getenv("RADAR_WORKSPACE", Path.cwd()))
EMAIL = os.getenv("RADAR_USER_EMAIL", "")

TEMPLATES = CLI_DIR / "templates" / "project-init"
MOUNT_SERVICES = ["radar_core_facade", "radar_ecosystem", "radar_tests", "radar_local_runner"]
