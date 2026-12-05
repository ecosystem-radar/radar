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

Small, dependency-free Python client for the radar APIs (stdlib only, no build).

```text
radar_tests          http://localhost:8094
radar_ecosystem      http://localhost:8093
radar_execution_orchestrator http://localhost:8095
radar_core_facade    http://localhost:8090
```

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
radar ecosystem ls                 list ecosystems, project, unit count, ground state
radar ecosystem status <name>      component status of one ground
radar ecosystem start <name>       create the ground if needed and start it
radar ecosystem stop <name>        stop a ground

radar project ls                   list projects (prompts for email if needed)
radar project init [path]          create the example project structure
radar project attach <path>        mount and attach a local project
radar project detach <name>        detach a project and remove its symlink

radar feature ls                   list feature files
radar feature run <feature>        run one feature and print scenario results

radar step ls                      list scan-step definitions

radar plan ls                      list feature plans
radar plan start <plan>            start a plan asynchronously, print the run id
radar plan status <run-id>         show plan progress and feature results
radar plan run <plan>              run a plan synchronously

radar config                       show endpoints, folders and workspace
```

Every command is also available through `python3 cli/radar.py <group> <command>`;
`radar --help` and `radar <group> --help` print the details.

## Create a project

```bash
radar project init
```

creates:

```text
ecosystems/example/example.json
ecosystems/example/resources/http/hello.json
tests/features/example/hello.feature
tests/plans/example/example.yaml
tests/resources/example/http/hello-parameters.json
README.md
```

Existing files are skipped. Pass a path to create it elsewhere:
`radar project init project-a`.

## Attach a local project

```bash
radar project attach ~/projects/my-project
```

The command logs in with the account email (prompt, `--email` or
`RADAR_USER_EMAIL`), writes the bind mount into `docker-compose.override.yml`,
recreates core-facade, ecosystem, tests and the local runner, creates the
`projects/<name>` symlink and calls `POST /api/projects/attach`. Project name
defaults to the folder name; override it with `--name`.

Detach with:

```bash
radar project detach my-project
```

## Examples

```bash
radar ecosystem ls
radar ecosystem start radar-http
radar ecosystem status radar-http
radar ecosystem stop radar-http

radar plan start radar/radar-full-testing.yaml
radar plan status <run-id>
```

## Configuration

Environment variables:

```text
RADAR_TESTS_URL                     default http://localhost:8094
RADAR_ECOSYSTEM_URL                 default http://localhost:8093
RADAR_ORCHESTRATOR_URL              execution orchestrator URL, default http://localhost:8095
RADAR_DOCKER_CONSOLE_URL            legacy alias for RADAR_ORCHESTRATOR_URL
RADAR_CORE_URL                      default http://localhost:8090
RADAR_WORKSPACE                     default current folder (project init)
RADAR_USER_EMAIL                    optional account email
RADAR_PROJECTS_DIRECTORY            default <repo>/projects
RADAR_ATTACHED_PROJECTS_DIRECTORY   default /attached-projects
RADAR_COMPOSE_DIRECTORY             default <repo>/docker
RADAR_COMPOSE_OVERRIDE_FILE         default docker-compose.override.yml
```

`radar config` prints the active values. The CLI has no database and does not
own Docker; it calls the same HTTP endpoints as the UI.
