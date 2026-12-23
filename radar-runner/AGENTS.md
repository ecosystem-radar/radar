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
POST /internal/runner/grounds/start      {branchId, ecosystemId}
POST /internal/runner/features/run       {groundId, branchId, featureId}
POST /internal/runner/grounds/stop       {groundId}
```

The branch id is mandatory. Ground names and Compose projects include it:

```text
<ecosystem>-<branchId>-ground
```

The feature test container runs on `<ground>-ground_default` and receives
`BRANCH` and `FEATURE`; it downloads the feature and resources from central for
that branch.

## Structure

```text
com.radar.runner
├── testing                # GroundSessionService, FeatureTestContainerService, RunnerTestController
├── render                 # GroundRenderer, EcosystemRestClient, GroundName
├── backend/dockermac      # DockerComposeService
├── attach                 # RunnerAttachService (central project attach)
├── extensions             # extension cache
├── home                   # runner config/home
├── config                 # LocalRunnerProperties
└── RadarRunnerApplication
```

Key classes:

- `GroundSessionService` — owns one active ground session at a time.
- `GroundRenderer` — downloads the branch's ecosystem and renders the ground.
- `FeatureTestContainerService` — downloads feature/resources for the branch,
  starts the feature executor container and collects its result.
- `DockerComposeService` — synchronous `docker compose build` + `up -d --wait`,
  or `down`.

## Ground storage

Generated grounds are disposable Compose projects. Their root is controlled by
`GROUND_DIRECTORY`:

| Launcher | Ground directory |
| --- | --- |
| `./start-runner.sh` (source checkout) | `<repository>/docker/ground` |
| installed macOS runner | `~/.radar/runner/ground` |
| Debian / RPM package | `/var/lib/radar-runner/ground` (set in `/etc/radar-runner/radar-runner.env`) |
| no environment override | `/ground` (legacy fallback) |

Each run writes one directory per ecosystem and branch:
`<ground directory>/<ecosystem>-<branchId>/docker-compose.yml`.

## Compose paths

`DockerComposeService` derives:

```text
composeFile      = <ground directory>/<ecosystem>-<branchId>/docker-compose.yml
projectName      = <ecosystem>-<branchId>-ground
projectDirectory = <ground directory>/<ecosystem>-<branchId> (for --project-directory)
```

`--project-directory` resolves relative bind mounts; `-p` keeps the project name
stable. Build contexts resolve against the ground directory.

## Build

The Dockerfile uses repository-root context:

```bash
docker build -f radar-runner/Dockerfile -t radar-runner:local .
```

## Gotchas

- Docker socket mount is privileged; dev only.
- Compose file metadata (`labels`) and ecosystem unit definitions must stay
  aligned.
- Multiple grounds can run; don't reintroduce a single-ground guard.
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
