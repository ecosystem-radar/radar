# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
# Licensed under the Apache License, Version 2.0

"""Project and branch context resolution for branch-aware API calls."""

import re
import urllib.parse
from pathlib import Path

from radar_cli import config
from radar_cli.errors import RadarError
from radar_cli.http import CLIENT, url

UUID = re.compile(r"^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")


def project_id_from_config(value):
    path = Path(value).expanduser()
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except OSError as error:
        raise RadarError(f"could not read project config: {path}") from error
    in_project = False
    for raw in lines:
        stripped = raw.strip()
        if not stripped or stripped.startswith("#"):
            continue
        if not raw[0].isspace():
            in_project = stripped == "project:"
            continue
        if not in_project:
            continue
        key, separator, value = stripped.partition(":")
        if not separator or key.strip() != "id":
            continue
        candidate = value.split("#", 1)[0].strip().strip("'\"")
        if candidate:
            if not UUID.fullmatch(candidate):
                raise RadarError(f"project.id is not a UUID in {path}")
            return candidate
    raise RadarError(f"project.id is missing in {path}")


def resolve_project(value=None, project_config=None):
    candidate = (value or "").strip()
    if not candidate and project_config:
        candidate = project_id_from_config(project_config)
    if not candidate:
        candidate = (config.PROJECT_ID or "").strip()
    if not candidate:
        raise RadarError("project is required")
    if not UUID.fullmatch(candidate):
        raise RadarError("project must be a project id; use --project-config radar-config.yaml")
    return candidate


def project_from_entity(entity_id):
    if not entity_id or not entity_id.startswith("/"):
        return None
    parts = [part for part in entity_id.split("/") if part]
    if len(parts) < 2 or not UUID.fullmatch(parts[0]):
        return None
    return parts[0]


def resolve_branch(project_id, value=None):
    branches = CLIENT.get(url(config.CORE_URL, f"/api/projects/{project_id}/branches"))
    if value:
        for branch in branches:
            if value in {branch.get("id"), branch.get("name")}:
                return str(branch.get("id"))
        raise RadarError(f"branch not found in project {project_id}: {value}")
    for branch in branches:
        if branch.get("kind") == "main":
            return str(branch.get("id"))
    for branch in branches:
        if branch.get("name") == "main":
            return str(branch.get("id"))
    raise RadarError(f"project {project_id} has no main branch")


def feature_id(reference, project_id):
    value = reference.strip()
    if value.startswith("/"):
        return value
    if value.startswith("tests/features/"):
        return f"/{project_id}/{value}"
    return f"/{project_id}/tests/features/{value}"


def plan_id(reference, project_id):
    value = reference.strip()
    if value.startswith("/"):
        return value
    if value.startswith("tests/plans/"):
        return f"/{project_id}/{value}"
    return f"/{project_id}/tests/plans/{value}"


def ecosystem_id(reference, project_id):
    value = reference.strip()
    if value.startswith("/"):
        return value
    if value.startswith("ecosystems/definitions/"):
        return f"/{project_id}/{value}"
    if value.endswith(".json"):
        return f"/{project_id}/ecosystems/definitions/{value}"
    return f"/{project_id}/ecosystems/definitions/{value}.json"


def resolve_entity(reference, project=None, project_config=None, kind="entity"):
    existing_project = project_from_entity(reference)
    if existing_project:
        return existing_project, reference
    resolved = resolve_project(project, project_config)
    if kind == "feature":
        return resolved, feature_id(reference, resolved)
    if kind == "plan":
        return resolved, plan_id(reference, resolved)
    return resolved, reference


def query(parameters):
    return "&".join(f"{key}={urllib.parse.quote(str(value))}" for key, value in parameters.items() if value is not None)
