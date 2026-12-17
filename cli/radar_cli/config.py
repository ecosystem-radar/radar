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
ORCHESTRATOR_URL = os.getenv("RADAR_ORCHESTRATOR_URL", "http://localhost:8095")
CORE_URL = os.getenv("RADAR_CORE_URL", "http://localhost:8090")

WORKSPACE = Path(os.getenv("RADAR_WORKSPACE", Path.cwd()))
EMAIL = os.getenv("RADAR_USER_EMAIL", "")
PROJECT_ID = os.getenv("RADAR_PROJECT_ID", "00000000-0000-0000-0000-000000000001")

TEMPLATES = PACKAGE_DIR / "templates" / "project-init"
