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

"""Project scaffolding from cli/templates/project-init."""

import shutil
from pathlib import Path

from radar_cli import config


def resolve_workspace(path):
    requested = Path(path or ".").expanduser()
    return (requested if requested.is_absolute() else config.WORKSPACE / requested).resolve()


def create_project(path):
    target = resolve_workspace(path)
    manifest = (config.TEMPLATES / "manifest.txt").read_text().splitlines()
    created, skipped = [], []
    for relative in manifest:
        relative = relative.strip()
        if not relative or relative.startswith("#"):
            continue
        destination = target / relative
        if destination.exists():
            skipped.append(relative)
            continue
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(config.TEMPLATES / relative, destination)
        created.append(relative)
    return target, created, skipped
