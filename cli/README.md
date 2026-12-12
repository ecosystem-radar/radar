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
radar_tests          http://localhost:8094
radar_execution_orchestrator http://localhost:8095
radar_central    http://localhost:8090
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
See `docs/python-cli.md`.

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
radar install runner central       install both the runner and central
radar install runner                install only the runner
radar install central               install only central

radar ecosystem ls                 list ecosystems, project, unit count, ground state
radar ecosystem status <name>      component status of one ground
radar ecosystem start <name>       create the ground if needed and start it
radar ecosystem stop <name>        stop a ground

radar attach [path]                attach a project from radar-config.yaml
radar project ls                   list projects (prompts for email if needed)
radar gitlab-init [path]           create radar-config.yaml and a starter project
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
radar gitlab-init
```

It asks for the project name, account email, Git branch and the radar folder
inside the repository (`radar` by default), then creates:

```text
radar-config.yaml
<radar folder>/README.md
<radar folder>/ecosystems/<project>/<project>.json
<radar folder>/ecosystems/<project>/resources/http/hello.json
<radar folder>/tests/features/<project>/rest-api-answers-feature.rfl
<radar folder>/tests/plans/<project>/<project>-full-cover-check.yaml
<radar folder>/tests/resources/<project>/http/http-get-request-params.json
```

Commit and push these files. The Radar Git import reads the project name,
branch and radar path from `radar-config.yaml`; only the repository URL and
access token are entered in the UI. Pass a path to initialize another checkout:
`radar gitlab-init ~/code/billing-service`.

## Attach from radar-config.yaml

A project can describe itself in its root:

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

```bash
radar attach ~/projects/billing-service
```

The CLI reads the config and logs in with the configured email, so it does not
prompt. With `integration: local` it runs the same bind-mount and symlink flow as
`radar project attach`; with `integration: git` it calls
`POST /api/projects/attachRemoteGitProject`, which checks out the repository into
the managed `.checkouts` folder and links the radar path into `projects/`. The
repository URL is required by the CLI config; the API reads project name, branch
and radar path from `radar-config.yaml`. Pass a token with `--token` when the
repository is private; the settings page can store it later.

## Attach a local project

```bash
radar project attach ~/projects/my-project
```

The command logs in with the account email (prompt, `--email` or
`RADAR_USER_EMAIL`), writes the bind mount into `docker-compose.override.yml`,
recreates radar-central, ecosystem, tests and the local runner, creates the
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
RADAR_CORE_URL                      default http://localhost:8090
RADAR_WORKSPACE                     default current folder (gitlab-init)
RADAR_USER_EMAIL                    optional account email
RADAR_PROJECTS_DIRECTORY            default <repo>/projects
RADAR_ATTACHED_PROJECTS_DIRECTORY   default /attached-projects
RADAR_COMPOSE_DIRECTORY             default <repo>/docker
RADAR_COMPOSE_OVERRIDE_FILE         default docker-compose.override.yml
```

`radar config` prints the active values. The CLI has no database and does not
own Docker; it calls the same HTTP endpoints as the UI.
