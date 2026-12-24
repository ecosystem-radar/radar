# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
# Licensed under the Apache License, Version 2.0

"""Project and branch context resolution for branch-aware API calls."""

import re
import urllib.parse

from radar_cli import config
from radar_cli.errors import RadarError
from radar_cli.http import CLIENT, url

UUID = re.compile(r"^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")


def login_if_needed(email=None):
    if CLIENT.cookie:
        return
    address = (email or config.EMAIL or input("Email: ")).strip()
    if not address:
        raise RadarError("email is required to resolve a project by name")
    CLIENT.login(address)


def resolve_project(value=None, email=None):
    candidate = (value or config.PROJECT_ID).strip()
    if not candidate:
        raise RadarError("project is required")
    if UUID.fullmatch(candidate):
        return candidate
    login_if_needed(email)
    projects = CLIENT.get(url(config.CORE_URL, "/api/projects"))
    for project in projects:
        if candidate in {project.get("id"), project.get("name")}:
            return str(project.get("id"))
    raise RadarError(f"project not found: {candidate}")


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


def resolve_entity(reference, project=None, email=None, kind="entity"):
    existing_project = project_from_entity(reference)
    if existing_project:
        return existing_project, reference
    resolved = resolve_project(project, email)
    if kind == "feature":
        return resolved, feature_id(reference, resolved)
    if kind == "plan":
        return resolved, plan_id(reference, resolved)
    return resolved, reference


def query(parameters):
    return "&".join(f"{key}={urllib.parse.quote(str(value))}" for key, value in parameters.items() if value is not None)
