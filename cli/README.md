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

radar ecosystem ls [--project P] [--branch B]  list ecosystem definitions

radar branch ls [--project P]       list branches (id, name, kind)
radar branch create <name> [--project P]
radar branch delete <name> [--project P]
radar branch merge <name> [--project P]
radar project ls                   list projects
radar gitlab-init [path]           create radar-config.yaml and a starter project for Git import

radar feature ls [--project P] [--branch B]  list feature files
radar feature run <feature> [--ecosystem E] [--project P] [--branch B] [--var NAME=VALUE]...  run one feature

radar step ls                      list scan-step definitions

radar plan ls [--project P] [--branch B]  list feature plans
radar plan start <plan> [--project P] [--branch B] [--var NAME=VALUE]...  start a plan
radar plan status <run-id>         show plan progress and feature results
radar plan run <plan> [--project P] [--branch B] [--var NAME=VALUE]...  run a plan
radar ci run <plan> [--project P] [--project-config PATH] [--branch B] [--commit SHA] [--var NAME=VALUE]...  run CI commit branch

radar config                       show endpoints, folders and workspace
```

Every command is also available through `python3 cli/radar.py <group> <command>`;
`radar --help` and `radar <group> --help` print the details. Commands default to the managed radar-project and its main branch; use `--project` or `--project-config radar-config.yaml`, plus `--branch`, to select another context. Branch arguments accept either a branch id or a human branch name.

## Run variables

`feature run`, `plan start`, `plan run` and `ci run` accept repeatable
`--var NAME=VALUE` options. For CI, pass the project ID, current commit and
branch explicitly to `ci run` with `--project` or `--project-config`, `--commit`
and `--branch`. CI jobs should not depend on the CLI looking up a project by
name or reading commit and branch from the environment. The values are passed to the Radar run
and are available as `{{NAME}}` placeholders (with optional
`{{NAME|default}}` fallback) in every ecosystem definition.

```bash
radar ci run tests/plans/payments/payment-email.yaml \
  --project <project-id> --branch test --commit <commit-sha> \
  --var IMAGE_TAG_STABLE_ENV=prod-latest \
  --var RADAR_IMAGE_TAG=radar-prod-snapshot-<commit-sha>
```

## Create a project

```bash
radar gitlab-init
```

It asks for the project name, then creates:

```text
radar-config.yaml
./README.md
./radar/ecosystems/definitions/hello-world-ecosystem.json
./radar/ecosystems/resources/http/hello.json
./radar/tests/features/<project>/hello-world.rfl
./radar/tests/plans/<project>/simple-plan-one-feature-only.yaml
./radar/tests/resources/<project>/http/hello-parameters.json
```

Commit and push these files. Radar files live under the fixed `radar/` folder in
the repository; application source can live next to it at the repository root.
Radar IDs and UI paths omit that folder (`/tests/...`, `/ecosystems/...`). The Radar
Git import reads the project name and Radar project ID from `radar-config.yaml`;
only the repository URL, access token and branch are entered in the UI. The token needs the
`read_repository`, `write_repository` and `api` scopes; see
[GitLab integration](../documentation/operations/gitlab-integration.md). Pass a
path to initialize another checkout:
`radar gitlab-init ~/code/billing-service`.

## Examples

```bash
radar ecosystem ls
radar branch ls
radar branch create feature/test
radar plan ls --branch feature/test
radar plan start prod/radar-full-regression.yaml --branch feature/test
radar plan status <run-id>
radar branch merge feature/test
radar ci run tests/plans/payments/payment-email.yaml --project-config radar-config.yaml --branch main --commit <commit-sha>
```

## Configuration

Environment variables:

```text
RADAR_TESTS_URL                     default http://localhost:8092/tests-api
RADAR_ECOSYSTEM_URL                 default http://localhost:8092/launcher-api
RADAR_CORE_URL                      default http://localhost:8090
RADAR_PROJECT_ID                    default managed radar-project id
RADAR_WORKSPACE                     default current folder (gitlab-init)
RADAR_CI_POLL_TIMEOUT_SECONDS       optional CI polling timeout override
```

`radar config` prints the active values. The CLI has no database and does not
own Docker; it calls the same HTTP endpoints as the UI.
