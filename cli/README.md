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

# radar CLI

Small Python client for the radar APIs. It uses only the Python standard library
and is published as the `radar-cli` package.

```text
tests API            http://localhost:8092/tests-api
ecosystem API        http://localhost:8092/launcher-api
radar_execution_orchestrator http://localhost:8095
radar_central        http://localhost:8090
```

## Install

```bash
pipx ensurepath
exec "$SHELL"
pipx install radar-cli
radar --version
```

Or with pip:

```bash
python -m pip install --user radar-cli
```

The same wheel is attached to every GitHub Release for offline installation.
See `documentation/install/python-cli.md`.

## Start

From the repository root:

```bash
./start-cli.sh ecosystem ls
```

or run the script directly:

```bash
python3 cli/radar.py ecosystem ls
```

`start-cli.sh` is a thin wrapper around `cli/radar.py`; there is no shell prompt
and no tab completion. Every command is a single run, like the Docker CLI. The
implementation lives in `cli/radar_cli/` (config, HTTP client, compose mounts and
one `commands/` module per group); `cli/AGENTS.md` describes the layout.

## Commands

```text
radar install --check              show detected OS, architecture and install target
radar install runner central       install both, register and connect the runner
radar install runner                install only the runner
radar install central               install only central

radar install central               install only central

radar runner autostart status       show macOS runner login autostart state
radar runner autostart enable       enable macOS runner login autostart
radar runner autostart disable      disable macOS runner login autostart

radar ecosystem ls [--project P] [--branch B]  list ecosystems, project, unit count, ground state
radar ecosystem status <name>      component status of one ground
radar ecosystem start <name>       create the ground if needed and start it
radar ecosystem stop <name>        stop a ground

radar branch ls [--project P]       list branches (id, name, main)
radar branch create <name> [--project P]
radar branch delete <name> [--project P]
radar branch merge <name> [--project P]
radar project ls                   list projects (prompts for email if needed)
radar gitlab-init [path]           create radar-config.yaml and a starter project for Git import

radar feature ls [--project P] [--branch B]  list feature files
radar feature run <feature> [--ecosystem E] [--project P] [--branch B]  run one feature

radar step ls                      list scan-step definitions

radar plan ls [--project P] [--branch B]  list feature plans
radar plan start <plan> [--project P] [--branch B]  start a plan
radar plan status <run-id>         show plan progress and feature results
radar plan run <plan> [--project P] [--branch B]  run a plan

radar config                       show endpoints, folders and workspace
```

Every command is also available through `python3 cli/radar.py <group> <command>`;
`radar --help` and `radar <group> --help` print the details. Commands default to the built-in project and its main branch; use `--project` and `--branch` to select another context. Branch arguments accept either a branch id or a human branch name.

## Create a project

```bash
radar gitlab-init
```

It asks for the project name, account email, Git branch and the radar folder
inside the repository (`.` by default; radar files live at the repository root), then creates:

```text
radar-config.yaml
./README.md
./ecosystems/<project>/<project>.json
./ecosystems/<project>/resources/http/hello.json
./tests/features/<project>/rest-api-answers-feature.rfl
./tests/plans/<project>/<project>-full-cover-check.yaml
./tests/resources/<project>/http/http-get-request-params.json
```

Commit and push these files. The Radar Git import reads the project name,
branch and radar path from `radar-config.yaml`; only the repository URL and
access token are entered in the UI. Pass a path to initialize another checkout:
`radar gitlab-init ~/code/billing-service`.

## Examples

```bash
radar ecosystem ls
radar branch ls
radar branch create feature/test
radar plan ls --branch feature/test
radar plan start radar/radar-full-testing.yaml --branch feature/test
radar plan status <run-id>
radar branch merge feature/test
```

## Configuration

Environment variables:

```text
RADAR_TESTS_URL                     default http://localhost:8092/tests-api
RADAR_ECOSYSTEM_URL                 default http://localhost:8092/launcher-api
RADAR_ORCHESTRATOR_URL              default http://localhost:8095
RADAR_CORE_URL                      default http://localhost:8090
RADAR_PROJECT_ID                    default built-in radar-project id
RADAR_WORKSPACE                     default current folder (gitlab-init)
RADAR_USER_EMAIL                    optional account email
```

`radar config` prints the active values. The CLI has no database and does not
own Docker; it calls the same HTTP endpoints as the UI.
