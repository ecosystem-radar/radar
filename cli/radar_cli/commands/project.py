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

import re
from radar_cli import config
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


def ls(args):
    login_if_needed(args.email)
    rows = [[item.get("name", ""), item.get("integrationType", "") or "-", item.get("ecosystems", 0),
             item.get("plans", 0), item.get("features", 0)]
            for item in CLIENT.get(url(config.CORE_URL, "/api/projects"))]
    if not rows:
        print("No projects found.")
        return
    table(["PROJECT", "TYPE", "ECOSYSTEMS", "PLANS", "FEATURES"], rows)


PROJECT_NAME = re.compile(r"^[a-z][a-z0-9]*(?:-[a-z0-9]+)*$")


def gitlab_init(args):
    def ask(label, default=""):
        suffix = f" [{default}]" if default else ""
        value = input(f"{label}{suffix}: ").strip()
        return value or default

    name = (args.name or ask("Project name")).strip()
    if not name:
        raise RadarError("project name is required")
    if not PROJECT_NAME.fullmatch(name):
        raise RadarError(
            f"invalid project name: {name!r}. Use lowercase Latin letters, digits and hyphens, e.g. billing-service")
    email = (args.email or ask("Email for authorization", config.EMAIL)).strip()
    branch = (args.branch or ask("Git branch", "main")).strip() or "main"
    radar_path = (args.radar_path or ask("Radar folder inside project", "radar")).strip() or "radar"

    target, radar_root, created, skipped = create_project(
        args.path, name, email, branch, radar_path)
    print(f"Project root: {target}")
    print(f"Radar root:   {radar_root}")
    print(f"Config:       {target / 'radar-config.yaml'}")
    if created:
        print("\nCreated:")
        for item in created:
            print(f"  {item}")
    if skipped:
        print("\nAlready present (skipped):")
        for item in skipped:
            print(f"  {item}")
    print("\nImport values (stored in radar-config.yaml):")
    print(f"  Name:       {name}")
    print(f"  Email:      {email}")
    print(f"  Branch:     {branch}")
    print(f"  Radar path: {radar_path}")
    print("\nNext: commit and push the generated files, then import the repository in Radar")
    print("      using only its repository URL and access token.")
