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

"""Create a radar-config.yaml and the starter radar project."""

import shutil
import uuid
from pathlib import Path

from radar_cli import config
from radar_cli.errors import RadarError


def resolve_workspace(path):
    requested = Path(path or ".").expanduser()
    return (requested if requested.is_absolute() else config.WORKSPACE / requested).resolve()


def personalize_content(content, name):
    replacements = (
        ("/tests/features/example/", f"/tests/features/{name}/"),
        ("/tests/plans/example/", f"/tests/plans/{name}/"),
        ("/tests/resources/example/", f"/tests/resources/{name}/"),
        ("tests/features/example/", f"tests/features/{name}/"),
        ("tests/plans/example/", f"tests/plans/{name}/"),
        ("tests/resources/example/", f"tests/resources/{name}/"),
        ("radar plan run example/", f"radar plan run {name}/"),
    )
    for old, replacement in replacements:
        content = content.replace(old, replacement)
    return content


def create_project(path, name, email, branch):
    target = resolve_workspace(path)
    config_file = target / "radar-config.yaml"
    if config_file.exists():
        raise RadarError(f"radar-config.yaml already exists: {config_file}")

    manifest = (config.TEMPLATES / "manifest.txt").read_text().splitlines()
    created, skipped = [], []
    for relative in manifest:
        relative = relative.strip()
        if not relative or relative.startswith("#"):
            continue
        renamed = "/".join(part.replace("example", name) for part in relative.split("/"))
        destination = target / renamed
        if destination.exists():
            skipped.append(str(destination.relative_to(target)))
            continue
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(config.TEMPLATES / relative, destination)
        if destination.suffix in {".md", ".json", ".rfl", ".yaml", ".yml"}:
            destination.write_text(
                personalize_content(destination.read_text(encoding="utf-8"), name),
                encoding="utf-8")
        created.append(str(destination.relative_to(target)))

    config_file.write_text(
        "project:\n"
        f"  name: {name}\n"
        f"  id: {uuid.uuid4()}\n"
        "  integration: git\n"
        f"  email: {email}\n"
        f"  branch: {branch}\n",
        encoding="utf-8",
    )
    created.insert(0, "radar-config.yaml")
    return target, created, skipped
