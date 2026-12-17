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

# cli — AGENTS.md

Dependency-free Python CLI for the radar APIs. No build step, no shell, no
autocompletion: every command is a single run, Docker-CLI style.

## Architecture

```text
radar.py              entry point: calls radar_cli.app.main
radar_cli/
  app.py              parse argv, run the handler, print RadarError
  context.py          project/branch resolution for branch-aware commands
  parser.py           argparse wiring for every command group
  config.py           URLs, folders and env defaults
  errors.py           RadarError
  http.py             JSON client + radar_user cookie
  output.py           plain-text tables
  scaffold.py         gitlab-init (templates)
  commands/           one module per group: branch, ecosystem, project, feature, step, plan, config, install, runner
radar_cli/templates/  project-init template copied by `gitlab-init`
```

The CLI has no database and does not own Docker. It calls the same endpoints as
the frontend and uses `docker compose` only for the central installation.

## Commands

```text
radar install --check | runner | central | runner central
radar ecosystem ls | status <name> | start <name> | stop <name>
radar feature ls [--project P] [--branch B] | run <feature> [--ecosystem E]
radar step ls
radar plan ls | start <plan> | status <run-id> | run <plan>
radar branch ls | create <name> | delete <name> | merge <name>
radar config
```

## Attach from radar-config.yaml

`radar attach [path]` reads `radar-config.yaml` (also accepts the `radar-condig`
spelling) from the project root. It uses the configured email for login and
requires `project.name`, `project.id` and `project.integration`:

```yaml
project:
  name: billing-service
  id: 88ad5fe3-146e-453f-9785-b59b4372176b
  integration: git
  email: user@example.com
  branch: main
  radarPath: .
  url: http://host.docker.internal:8929/group/project.git
```

`integration: git` calls `POST /api/projects/attachRemoteGitProject` with the name,
id, type and email; projects are imported from Git, not mounted from the host.

## Configuration

Environment variables (all optional):

```text
RADAR_TESTS_URL, RADAR_ECOSYSTEM_URL, RADAR_ORCHESTRATOR_URL, RADAR_CORE_URL
RADAR_PROJECT_ID, RADAR_WORKSPACE, RADAR_USER_EMAIL
```

Feature, plan and ecosystem commands default to `RADAR_PROJECT_ID` (the built-in project) and its main branch; use `--project` and `--branch` to select another context. `radar branch` manages branches by project id or name. `radar config` prints the active values.

## Run

```bash
./start-cli.sh ecosystem ls
# or
python3 cli/radar.py ecosystem ls
```

## Python conventions

- Standard library only; no third-party dependencies.
- Keep argparse wiring in `parser.py`; one module per group in `commands/`.
- Handlers receive the argparse namespace and print their own output.
- Raise `RadarError` for user-facing failures; `app.main()` prints `Error: ...`.
- UI documentation lives in `frontend-vue/src/assets/faq-pages.json`; keep it in sync with this
  README and the parser.
