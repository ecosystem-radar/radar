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

# radar-runner — AGENTS.md

Execution-plane service for Docker Compose grounds and feature test containers.
radar-central calls it directly for plan and feature execution.

## Role and dependency

- Spring Boot 3.5 Spring MVC service, external port 8091. It is started with
  `./start-runner.sh`.
- Gradle dependencies: `radar-projects` (branch-aware project paths) and
  `ecosystem` (unit definitions/rendering).
- Reads unit and step extensions from its local `~/.radar/runner/cache`,
  re-downloading jars whose SHA-256 hash changed; step resources are extracted
  under `cache/steps/scansteps`.
- Uses the mounted Docker socket to inspect containers and run Compose.
- Attaches feature test containers to the branch-scoped ground network.
- Mirrors the Radar project path layout in the ephemeral feature-test workspace:
  files are written under `projects/<projectId>/<branchId>/radar/...` so the
  feature executor's shared `ProjectRepository` resolves public IDs the same way
  as radar-central.
- Owns no database and no durable ground history.

## Internal API

```text
POST /internal/runner/grounds/start      {branchId, ecosystemId, variables}
POST /internal/runner/features/run       {groundId, branchId, featureId}
POST /internal/runner/grounds/stop       {groundId}
```

The branch id is mandatory. The runner keeps at most one ground active; starting
a new ground stops the current one. The ground id is `branchId:ecosystemId`; the
Compose project and network are named from the ecosystem name:

```text
<ecosystem>-ground
<ecosystem>-ground_default
```

At most one feature runs at a time while a ground is active. The feature test
container runs on the ground network and receives `BRANCH` and `FEATURE`; it
downloads the feature and resources from central for that branch.

## Structure

```text
com.radar.runner
├── testing                # GroundSessionService, FeatureTestContainerService, RunnerTestController
├── render                 # GroundRenderer, EcosystemRestClient
├── backend/dockermac      # DockerComposeService
├── attach                 # RunnerAttachService (central project attach)
├── extensions             # extension cache
├── home                   # RunnerHome, RunnerPaths, RunnerConfig
├── config                 # Spring wiring for runner properties
└── RadarRunnerApplication
```

Key classes:

- `GroundSessionService` — owns the one active ground session.
- `GroundRenderer` — downloads the branch's ecosystem, resolves the ground
  directory through `ProjectRepository`, and renders into it.
- `FeatureTestContainerService` — downloads feature/resources through its
  disposable `ProjectRepository` worktree, runs the single feature executor
  container, and collects its result.
- `DockerComposeService` — owns all Docker CLI commands: Compose build/up/down,
  runtime containers, and feature containers. Other runner services call it
  instead of building `docker` commands themselves.

## Path resolution

`RunnerPaths` is the single source of truth for the runner filesystem layout
and is injected everywhere paths are needed. `~/.radar/runner/config.yaml` is
the primary configuration. For every path the resolution order is explicit:

1. the environment variable, when the user set it;
2. the matching key in `~/.radar/runner/config.yaml`;
3. the runner-home default.

| Path | Environment override | config.yaml key |
| --- | --- | --- |
| extension/step cache | `RADAR_RUNNER_CACHE` | `cache` |
| temporary files | `RADAR_RUNNER_TEMP` | `temp` |
| generated grounds | `GROUND_DIRECTORY` | `grounds` |
| temporary project repository | `RADAR_PROJECTS_DIRECTORY` | `projects` |

Every launcher uses the same standard runner-home layout, including
`~/.radar/runner/ground` for generated grounds. Any custom location remains
available as an explicit config or environment override.

Non-path settings follow the same environment-first rule:
`RADAR_CENTRAL_URL`, `RADAR_HUB_URL`, `RADAR_RUNNER_ID`,
`RADAR_RUNNER_TYPE` and `RADAR_RUNNER_NAME` override `central.url`,
`hub.url` and the `runner` section. `server.port` is read from
`config.yaml`, unless `RUNNER_PORT` is set. The temporary project repository
uses the same order with `RADAR_PROJECTS_DIRECTORY` and the `projects` key.

Each run renders into the project repository layout under the ground root:

```text
<ground directory>/<projectId>/<branchId>/radar/rendered_ground/
```

The path is resolved by `ProjectRepository`; the ecosystem id identifies the
ground and the branch id comes from the start request.

Temporary ecosystem downloads use a disposable `ProjectRepository` rooted at
`<tmp>/ecosystems/`; the repository resolves
`<root>/<projectId>/<branchId>/radar/ecosystems/...` for sources and resources.
The project and branch come from the ecosystem id and request, not a random name.

## Compose paths

`DockerComposeService` derives:

```text
composeFile = <ground directory>/<projectId>/<branchId>/radar/rendered_ground/docker-compose.yml
projectName = <ecosystem>-ground
```

The Compose file's directory is the default project directory, so relative build
contexts and bind mounts resolve against the ground directory without an extra
flag. `-p` keeps the project name stable.

## Build

The Dockerfile uses repository-root context:

```bash
docker build -f radar-runner/Dockerfile -t radar-runner:local .
```

## Gotchas

- Docker socket mount is privileged; dev only.
- Compose file metadata (`labels`) and ecosystem unit definitions must stay
  aligned.
- One ground and one feature at a time is intentional; keep the single-ground guard.
- Do not add public ground-control endpoints here; the runner exposes only the
  internal API driven by radar-central for plan execution.

## Java conventions (mandatory)

- Do not use Java `record` types. Use Lombok `@Data` classes instead.
- CRUD request classes live in the slice `model` package, for example
  `CreateRequest` and `UpdateRequest`. Do not use DTOs as request bodies.
- Map models to DTOs and DTOs/request models to models with MapStruct
  (`org.mapstruct`, `componentModel = "spring"`). Do not hand-write mapping
  code or use Jackson `ObjectMapper` for this.
- Services accept CRUD request models (`CreateRequest`, `UpdateRequest`) and map
  them to models with MapStruct. Services return models and must not depend on
  DTO classes.
