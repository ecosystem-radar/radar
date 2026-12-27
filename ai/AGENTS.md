<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>

  Licensed under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License.
  You may obtain a copy of the License at

      http://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing, software
  distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  See the License for the specific language governing permissions and
  limitations under the License.
-->

# ai — AGENTS.md

MCP tool server for local Radar projects. It contains no LLM, no provider
settings and no database access. The external harness brings its own model; this
service only turns MCP tool calls into radar-central REST requests.

## Runtime

- Docker image: `python:3.12-slim` (`radar_ai`); compose service
  `radar_mcp_server`, port 8097.
- The service runs inside compose with `RADAR_CORE_URL=http://radar-central:8080`
  and `RADAR_HUB_URL=http://radar-hub:80`.
- It has no user session, cookie or authentication token. The compose port is
  bound to localhost.
- `mcpserver/server.py` is exposed through streamable HTTP at
  `http://localhost:8097/mcp`; `--stdio` remains available.

## Tools

The tools are deterministic and typed:

```text
radar_list_projects, radar_get_project, radar_create_project,
radar_update_project, radar_delete_project
radar_get_project_readme, radar_save_project_readme
radar_list_units, radar_read_unit, radar_list_steps, radar_read_step
radar_list_ecosystems, radar_read_ecosystem, radar_save_ecosystem
radar_list_features, radar_read_feature, radar_save_feature
radar_list_plans, radar_read_plan, radar_save_plan
radar_list_resources, radar_read_resource, radar_save_resource
radar_run_plan, radar_list_runs, radar_get_run, radar_stop_run
```

All tools operate on local projects. Project ids are explicit; the server
resolves each local project's main branch automatically. The typed save tools
use the current branch-aware REST APIs and never call a model.

The server also exposes workflow instructions and a `build_tested_microservice`
prompt. A harness can build a microservice image in its own workspace, reference
that image from a `docker-service` ecosystem unit, and test it with Radar. The
documented loop uses one stable image tag, rebuilding the same tag after fixes.
Use `radar_save_project_readme` for the Radar project description shown in the
UI.

## Layout

```text
mcpserver/server.py      MCP tools and radar-central REST bridge
mcpserver/__init__.py
requirements.txt         httpx, mcp, uvicorn
Dockerfile               python:3.12-slim
```

## Build

```bash
docker build -t radar_ai:local ai
```

## Gotchas

- `mcp` is pinned to 1.x; test any 2.x upgrade separately because it changes the
  starlette requirements.
- No Python test suite; verify through an MCP client and the frontend AI → MCP
  Radar page.
