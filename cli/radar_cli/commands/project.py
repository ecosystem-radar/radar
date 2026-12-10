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


CONFIG_NAMES = ("radar-config.yaml", "radar-condig.yaml", "radar-config.yml", "radar-condig.yml")


def find_project_config(root):
    for name in CONFIG_NAMES:
        candidate = root / name
        if candidate.is_file():
            return candidate
    raise RadarError(
        "project config not found: expected radar-config.yaml in " + str(root)
    )


def read_project_config(path):
    data = {}
    section = None
    for raw in path.read_text().splitlines():
        line = raw.split("#", 1)[0].rstrip()
        if not line.strip():
            continue
        stripped = line.strip()
        if not line.startswith((" ", "\t")) and stripped.endswith(":"):
            section = stripped[:-1].strip()
            data.setdefault(section, {})
            continue
        if ":" not in line:
            continue
        key, value = line.split(":", 1)
        key = key.strip()
        value = value.strip().strip("'\"")
        if line.startswith((" ", "\t")) and section:
            data.setdefault(section, {})[key] = value
        else:
            data[key] = value
    return data


def config_value(data, *keys):
    project = data.get("project") if isinstance(data.get("project"), dict) else None
    sources = [project, data]
    for source in sources:
        if not source:
            continue
        for key in keys:
            value = source.get(key)
            if value is not None and str(value).strip():
                return str(value).strip()
    return ""


def attach_local(source, name, email):
    login_if_needed(email)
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


def attach_from_config(args):
    requested = Path(args.path or ".").expanduser().resolve()
    if requested.is_file():
        root = requested.parent
        config_file = requested if requested.name in CONFIG_NAMES else find_project_config(root)
    else:
        root = requested
        config_file = find_project_config(root)
    if not root.is_dir():
        raise RadarError(f"project folder does not exist: {root}")
    data = read_project_config(config_file)
    name = config_value(data, "name", "projectName")
    external_id = config_value(data, "id", "projectId")
    integration = config_value(data, "integration", "integrationType", "type").lower()
    email = config_value(data, "email")
    git_url = config_value(data, "url", "gitUrl", "gitlabUrl") or (getattr(args, "url", None) or "")
    token = config_value(data, "token") or (getattr(args, "token", None) or "")
    branch = config_value(data, "branch") or (getattr(args, "branch", None) or "main")
    radar_path = config_value(data, "radarPath", "radar_path") or (getattr(args, "radar_path", None) or ".")
    if not name:
        raise RadarError(f"project name is missing in {config_file.name}")
    if not external_id:
        raise RadarError(f"project id is missing in {config_file.name}")
    if not integration:
        raise RadarError(f"integration type is missing in {config_file.name}")
    if integration in ("local", "local_simlink", "symlink"):
        attach_local(root, name, email or args.email)
        return
    if integration != "git":
        raise RadarError(f"unsupported integration type in {config_file.name}: {integration}")

    if not git_url:
        raise RadarError("Git repository URL is missing: set project.url in radar-config.yaml or pass --url")
    login_if_needed(email or args.email)
    project = CLIENT.post(url(config.CORE_URL, "/api/projects/attachRemoteGitProject"), {
        "url": git_url,
        "token": token,
        "branch": branch,
    })
    print("Remote project attached.")
    print(f"Name:         {project.get('name', name)}")
    print(f"Project id:   {external_id}")
    print(f"Type:         {project.get('integrationType', 'git')}")
    print(f"Ecosystems:   {project.get('ecosystems', 0)}")
    print(f"Plans:        {project.get('plans', 0)}")
    print(f"Features:     {project.get('features', 0)}")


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


def attach(args):
    source = Path(args.path).expanduser().resolve()
    if not source.is_dir():
        raise RadarError(f"project folder does not exist: {source}")
    name = (args.name or source.name).strip()
    if not name or "/" in name:
        raise RadarError(f"invalid project name: {name}")
    attach_local(source, name, args.email)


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

