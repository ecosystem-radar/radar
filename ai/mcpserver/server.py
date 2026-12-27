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

"""MCP tool server for local Radar projects.

This server is a thin, deterministic bridge to radar-central. The external
harness owns the model: it reads catalogs, writes project files and runs plans
through these tools. No LLM provider, token, database session or user session is
used here.

Run over streamable HTTP (default) or stdio:

    python -m mcpserver.server
    python -m mcpserver.server --stdio

radar-central URL comes from RADAR_CORE_URL, default http://localhost:8090.
"""

import argparse
import json
import os
import re
from pathlib import PurePosixPath
from typing import Any, Literal
from urllib.parse import quote

import httpx
from mcp.server.fastmcp import FastMCP

CORE_URL = os.getenv("RADAR_CORE_URL", "http://localhost:8090").rstrip("/")
HUB_URL = os.getenv("RADAR_HUB_URL", "http://localhost:8098").rstrip("/")
MCP_PORT = 8097
NAME = r"[A-Za-z0-9][A-Za-z0-9_-]*"

WORKFLOW_INSTRUCTIONS = """Radar MCP manages local Radar projects: ecosystems, features, plans, resources and plan runs.
A coding harness can also build a microservice image in the user's workspace and reference that image from a
docker-service unit, so Radar can test the service with real PostgreSQL and other units.

Recommended loop:
1. Inspect Radar catalogs with radar_list_units and radar_list_steps, and read the definitions you need.
2. Build the service in the workspace with a Dockerfile and a docker-compose.yml that builds its image.
3. Reuse ONE stable image tag for the whole iteration (for example users-service:dev). Rebuild that same tag after
   every fix; do not create a new tag per attempt.
4. Use Radar MCP to create a local project, write the ecosystem with the image, write features, plans and resources,
   run the plan, inspect the result and fix failures.
5. Document the architecture, API, image build and Radar test wiring with radar_save_project_readme.

Radar MCP does not run Docker builds itself; the harness builds the image with its own shell/tools. The project
description is the Radar README, not just the local source README."""

MICROSERVICE_PROMPT = """Build a simple Python microservice in the current workspace that lets clients create, read, update and delete users stored in PostgreSQL and returns JSON. Add a Dockerfile and a docker-compose.yml that builds the service image with one stable local tag (use the same tag on every rebuild, for example radar-users:dev) and runs the service with PostgreSQL.

Use Radar MCP to create a local Radar project, add an ecosystem that runs PostgreSQL and the service image you built, and write an end-to-end feature, plan and resources that exercise the JSON API and verify users are persisted.

Run the plan. If the service, image or tests fail, fix the code, rebuild the same image tag and rerun the same plan until it passes. Do not create a new image tag for each attempt.

Finish by writing the project README/description: use radar_save_project_readme to explain the architecture, API, Docker Compose build, image tag, PostgreSQL wiring and how to rerun the Radar plan; add a README in the Python workspace as well."""

mcp = FastMCP("radar", instructions=WORKFLOW_INSTRUCTIONS, host="0.0.0.0", port=MCP_PORT)


async def _request_url(method: str, url: str, *, params: dict | None = None, json_body: Any = None) -> Any:
    async with httpx.AsyncClient(timeout=httpx.Timeout(120.0, connect=10.0)) as client:
        try:
            response = await client.request(method, url, params=params, json=json_body)
        except httpx.HTTPError as error:
            raise RuntimeError(f"Cannot reach {url}: {error}") from error
    if response.status_code >= 400:
        detail = response.text.strip()
        try:
            payload = response.json()
            if isinstance(payload, dict):
                detail = str(payload.get("message") or payload.get("error") or detail)
        except ValueError:
            pass
        raise RuntimeError(f"{method} {url} failed (HTTP {response.status_code}): {detail[:1000]}")
    if not response.content:
        return None
    try:
        return response.json()
    except ValueError:
        return response.text


async def _request(method: str, path: str, *, params: dict | None = None, json_body: Any = None) -> Any:
    return await _request_url(method, f"{CORE_URL}{path}", params=params, json_body=json_body)


def _relative(path: str) -> str:
    value = path.strip().replace("\\", "/").lstrip("/")
    pure = PurePosixPath(value)
    if not value or pure.is_absolute() or any(part in (".", "..") for part in pure.parts):
        raise ValueError(f"invalid project-relative path: {path!r}")
    return str(pure)


def _feature_path(path: str) -> str:
    value = _relative(path)
    if not value.startswith("tests/features/"):
        value = f"tests/features/{value}"
    if not value.endswith(".rfl"):
        raise ValueError("feature path must end with .rfl")
    return value


def _plan_path(path: str) -> str:
    value = _relative(path)
    if not value.startswith("tests/plans/"):
        value = f"tests/plans/{value}"
    if not value.endswith((".yaml", ".yml")):
        raise ValueError("plan path must end with .yaml or .yml")
    return value


def _resource_path(root: Literal["tests", "ecosystems"], path: str) -> str:
    if root not in ("tests", "ecosystems"):
        raise ValueError("resource root must be 'tests' or 'ecosystems'")
    value = _relative(path)
    return f"{root}/resources/{value}"


def _ecosystem_id(project_id: str, name: str) -> str:
    value = name.strip()
    if not value or not re.fullmatch(NAME, value):
        raise ValueError(f"invalid ecosystem name: {name!r}")
    return f"/{project_id}/ecosystems/definitions/{value}.json"


def _project_entity(project_id: str, relative: str) -> str:
    _relative(project_id)
    return f"/{project_id}/{relative}"


async def _main_branch(project_id: str) -> str:
    branches = await _request("GET", f"/api/projects/{quote(project_id, safe='')}/branches")
    for branch in branches:
        if branch.get("kind") == "main":
            return str(branch["id"])
    raise RuntimeError(f"project {project_id} has no main branch")


async def _exists(path: str, branch_id: str, key: str, value: str) -> bool:
    items = await _request("GET", path, params={"branchId": branch_id})
    return any(str(item.get(key)) == value for item in items)


@mcp.tool()
async def radar_list_projects() -> dict:
    """List every local project visible to this Radar instance."""
    return {"projects": await _request("GET", "/api/projects")}


@mcp.tool()
async def radar_get_project(project_id: str) -> dict:
    """Return one project by id."""
    return await _request("GET", f"/api/projects/{quote(project_id, safe='')}")


@mcp.tool()
async def radar_create_project(name: str, description: str = "") -> dict:
    """Create a local Radar project with its own main branch and starter files."""
    body = {"name": name.strip(), "description": description}
    project = await _request("POST", "/api/projects", json_body=body)
    branch_id = await _main_branch(str(project["id"]))
    return {**project, "branchId": branch_id}


@mcp.tool()
async def radar_update_project(project_id: str, name: str, description: str = "") -> dict:
    """Rename or update the description of a project."""
    current = await _request("GET", f"/api/projects/{quote(project_id, safe='')}")
    body = {
        "name": name.strip(),
        "description": description,
        "organizationId": current["organizationId"],
    }
    return await _request("PUT", f"/api/projects/{quote(project_id, safe='')}", json_body=body)


@mcp.tool()
async def radar_get_project_readme(project_id: str) -> dict:
    """Read the Radar project description README."""
    branch_id = await _main_branch(project_id)
    return await _request(
        "GET",
        "/api/project-resources/file",
        params={"resourceId": _project_entity(project_id, "README.md"), "branchId": branch_id},
    )


@mcp.tool()
async def radar_save_project_readme(project_id: str, content: str) -> dict:
    """Create or update the Radar project description README."""
    branch_id = await _main_branch(project_id)
    return await _request(
        "PUT",
        "/api/project-resources/file",
        params={"branchId": branch_id},
        json_body={"resourceId": _project_entity(project_id, "README.md"), "content": content},
    )


@mcp.tool()
async def radar_delete_project(project_id: str) -> dict:
    """Delete a local project and its files. The built-in radar-project is protected."""
    await _request("DELETE", f"/api/projects/{quote(project_id, safe='')}")
    return {"deleted": project_id}


@mcp.tool()
async def radar_list_units() -> dict:
    """List ecosystem units, their versions and examples."""
    return {"units": await _request("GET", "/api/units")}


@mcp.tool()
async def radar_read_unit(unit: str) -> dict:
    """Read one unit definition. Use the unit name from radar_list_units."""
    return await _request("GET", f"/api/units/{quote(unit, safe='')}/source")


@mcp.tool()
async def radar_list_steps() -> dict:
    """List radar steps with their group, name, parameters and step definitions."""
    catalog = await _request_url("GET", f"{HUB_URL}/extensions/steps/catalog.json")
    return {"steps": list(catalog.get("steps") or [])}


@mcp.tool()
async def radar_read_step(group: str, name: str) -> dict:
    """Read one step definition by the group and name returned by radar_list_steps."""
    return await _request_url(
        "GET",
        f"{HUB_URL}/extensions/steps/{quote(group, safe='')}/{quote(name, safe='')}/source",
    )


@mcp.tool()
async def radar_list_ecosystems(project_id: str) -> dict:
    """List the ecosystems of a local project."""
    branch_id = await _main_branch(project_id)
    return {"ecosystems": await _request("GET", "/api/ecosystems", params={"branchId": branch_id})}


@mcp.tool()
async def radar_read_ecosystem(project_id: str, name: str) -> dict:
    """Read the source of one ecosystem."""
    branch_id = await _main_branch(project_id)
    return await _request(
        "GET",
        "/api/ecosystems/source",
        params={"ecosystemId": _ecosystem_id(project_id, name), "branchId": branch_id},
    )


@mcp.tool()
async def radar_save_ecosystem(project_id: str, name: str, content: dict[str, Any]) -> dict:
    """Create or update an ecosystem JSON document. content is the ecosystem object."""
    branch_id = await _main_branch(project_id)
    ecosystem_id = _ecosystem_id(project_id, name)
    if content.get("name") and content["name"] != name:
        raise ValueError(f"ecosystem content.name must match {name!r}")
    content["name"] = name
    serialized = json.dumps(content, ensure_ascii=False, indent=2) + "\n"
    exists = await _exists("/api/ecosystems", branch_id, "name", name)
    method = "PUT" if exists else "POST"
    return await _request(
        method,
        "/api/ecosystems/source",
        params={"branchId": branch_id},
        json_body={"ecosystemId": ecosystem_id, "content": serialized},
    )


@mcp.tool()
async def radar_list_features(project_id: str) -> dict:
    """List the features of a local project."""
    branch_id = await _main_branch(project_id)
    return {"features": await _request("GET", "/api/feature/catalog", params={"branchId": branch_id})}


@mcp.tool()
async def radar_read_feature(project_id: str, path: str) -> dict:
    """Read one feature source. path is relative to tests/features (with .rfl)."""
    branch_id = await _main_branch(project_id)
    feature_id = _project_entity(project_id, _feature_path(path))
    return await _request(
        "GET",
        "/api/feature/source",
        params={"featureId": feature_id, "branchId": branch_id},
    )


@mcp.tool()
async def radar_save_feature(project_id: str, path: str, content: str) -> dict:
    """Create or update a feature. path is relative to tests/features (with .rfl)."""
    branch_id = await _main_branch(project_id)
    relative = _feature_path(path)
    feature_id = _project_entity(project_id, relative)
    exists = await _exists("/api/feature/catalog", branch_id, "featureId", feature_id)
    method = "PUT" if exists else "POST"
    return await _request(
        method,
        "/api/feature/source",
        params={"branchId": branch_id},
        json_body={"featureId": feature_id, "content": content},
    )


@mcp.tool()
async def radar_list_plans(project_id: str) -> dict:
    """List the plans of a local project."""
    branch_id = await _main_branch(project_id)
    return {"plans": await _request("GET", "/api/feature/plan/plans", params={"branchId": branch_id})}


@mcp.tool()
async def radar_read_plan(project_id: str, path: str) -> dict:
    """Read one plan source. path is relative to tests/plans (with .yaml)."""
    branch_id = await _main_branch(project_id)
    plan_id = _project_entity(project_id, _plan_path(path))
    return await _request(
        "GET",
        "/api/feature/plan/source",
        params={"planId": plan_id, "branchId": branch_id},
    )


@mcp.tool()
async def radar_save_plan(project_id: str, path: str, content: str) -> dict:
    """Create or update a plan. path is relative to tests/plans (with .yaml)."""
    branch_id = await _main_branch(project_id)
    plan_id = _project_entity(project_id, _plan_path(path))
    exists = await _exists("/api/feature/plan/plans", branch_id, "planId", plan_id)
    method = "PUT" if exists else "POST"
    return await _request(
        method,
        "/api/feature/plan/source",
        params={"branchId": branch_id},
        json_body={"planId": plan_id, "content": content},
    )


@mcp.tool()
async def radar_list_resources(project_id: str, root: Literal["tests", "ecosystems"]) -> dict:
    """List resource files under tests/resources or ecosystems/resources."""
    branch_id = await _main_branch(project_id)
    resource_id = f"/{project_id}/{root}/resources"
    return {"resources": await _request(
        "GET",
        "/api/project-resources",
        params={"resourceId": resource_id, "branchId": branch_id},
    )}


@mcp.tool()
async def radar_read_resource(project_id: str, root: Literal["tests", "ecosystems"], path: str) -> dict:
    """Read one resource. path is relative to the selected resources root."""
    branch_id = await _main_branch(project_id)
    relative = _resource_path(root, path)
    resource_id = _project_entity(project_id, relative)
    file = await _request(
        "GET",
        "/api/project-resources/file",
        params={"resourceId": resource_id, "branchId": branch_id},
    )
    return {**file, "path": relative}


@mcp.tool()
async def radar_save_resource(project_id: str, root: Literal["tests", "ecosystems"], path: str, content: str) -> dict:
    """Create or update a resource under tests/resources or ecosystems/resources."""
    branch_id = await _main_branch(project_id)
    relative = _resource_path(root, path)
    resource_id = _project_entity(project_id, relative)
    return await _request(
        "PUT",
        "/api/project-resources/file",
        params={"branchId": branch_id},
        json_body={"resourceId": resource_id, "content": content},
    )


@mcp.tool()
async def radar_run_plan(project_id: str, path: str, variables: dict[str, str] | None = None) -> dict:
    """Start a plan run and return the run record. Poll radar_get_run for the final status."""
    branch_id = await _main_branch(project_id)
    plan_id = _project_entity(project_id, _plan_path(path))
    return await _request(
        "POST",
        "/api/feature/plan/start",
        params={"planId": plan_id, "branchId": branch_id},
        json_body=variables or {},
    )


@mcp.tool()
async def radar_list_runs(project_id: str) -> dict:
    """List recent plan runs for a project."""
    branch_id = await _main_branch(project_id)
    return {"runs": await _request(
        "GET",
        "/api/feature/plan/history",
        params={"projectId": project_id, "branchId": branch_id},
    )}


@mcp.tool()
async def radar_get_run(run_id: str) -> dict:
    """Return the current status and result tree of a plan run."""
    return await _request("GET", f"/api/feature/plan/history/{quote(run_id, safe='')}")


@mcp.tool()
async def radar_stop_run(run_id: str) -> dict:
    """Stop a queued or running plan run."""
    return await _request("POST", "/api/feature/plan/stop", params={"id": run_id})


@mcp.prompt(name="build_tested_microservice", description="Build a Python/PostgreSQL microservice and test it end to end with Radar MCP.")
def build_tested_microservice() -> str:
    return MICROSERVICE_PROMPT


def main() -> None:
    parser = argparse.ArgumentParser(description="radar MCP server")
    parser.add_argument("--stdio", action="store_true", help="serve over stdio instead of streamable HTTP")
    args = parser.parse_args()
    mcp.run(transport="stdio" if args.stdio else "streamable-http")


if __name__ == "__main__":
    main()
