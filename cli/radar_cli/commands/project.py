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

"""radar project ..."""

from pathlib import Path
from urllib.parse import quote

from radar_cli import config
from radar_cli.compose import cleanup_grounds, mount_project
from radar_cli.errors import RadarError
from radar_cli.http import CLIENT, url
from radar_cli.output import table
from radar_cli.scaffold import create_project


def login_if_needed(email):
    if CLIENT.cookie:
        return
    address = (email or config.EMAIL or input("Email: ")).strip()
    if not address:
        raise RadarError("email is required")
    CLIENT.login(address)


def remove_silently(path):
    try:
        if path.is_symlink():
            path.unlink()
    except OSError:
        pass


def ls(args):
    login_if_needed(args.email)
    rows = [[item.get("name", ""), item.get("integrationType", "") or "-", item.get("ecosystems", 0),
             item.get("plans", 0), item.get("features", 0)]
            for item in CLIENT.get(url(config.CORE_URL, "/api/projects"))]
    if not rows:
        print("No projects found.")
        return
    table(["PROJECT", "TYPE", "ECOSYSTEMS", "PLANS", "FEATURES"], rows)


def init(args):
    target, created, skipped = create_project(args.path)
    print(f"Project root: {target}")
    if created:
        print("\nCreated:")
        for item in created:
            print(f"  {item}")
    if skipped:
        print("\nAlready present (skipped):")
        for item in skipped:
            print(f"  {item}")
    print("\nNext: radar feature ls, radar plan ls or radar ecosystem start example")


def attach(args):
    source = Path(args.path).expanduser().resolve()
    if not source.is_dir():
        raise RadarError(f"project folder does not exist: {source}")
    name = (args.name or source.name).strip()
    if not name or "/" in name:
        raise RadarError(f"invalid project name: {name}")
    login_if_needed(args.email)
    mount_project(name, source, add=True)
    link = config.PROJECTS_DIR / name
    backend_path = f"{config.ATTACHED_DIR}/{name}"
    try:
        config.PROJECTS_DIR.mkdir(parents=True, exist_ok=True)
        if link.exists() or link.is_symlink():
            if not link.is_symlink():
                raise RadarError(f"project path exists and is not a symlink: {link}")
            link.unlink()
        link.symlink_to(Path(backend_path))
        project = CLIENT.post(url(config.CORE_URL, "/api/projects/attach"), {
            "name": name,
            "integrationType": "local_simlink",
            "folderPath": backend_path,
        })
        cleanup_grounds()
    except Exception:
        remove_silently(link)
        mount_project(name, source, add=False)
        raise
    print("Project attached.")
    print(f"Name:         {project.get('name', name)}")
    print(f"Link:         {link}")
    print(f"Backend path: {backend_path}")
    print(f"Type:         {project.get('integrationType', '')}")
    print(f"Ecosystems:   {project.get('ecosystems', 0)}")
    print(f"Plans:        {project.get('plans', 0)}")
    print(f"Features:     {project.get('features', 0)}")


def detach(args):
    login_if_needed(args.email)
    try:
        CLIENT.delete(url(config.CORE_URL, "/api/projects/detach?name=" + quote(args.name)))
    finally:
        link = config.PROJECTS_DIR / args.name
        if link.is_symlink():
            link.unlink()
        mount_project(args.name, None, add=False)
        cleanup_grounds()
    print(f"Project detached: {args.name}")

