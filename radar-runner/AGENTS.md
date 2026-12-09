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

Execution-plane service for Docker Compose grounds. It implements the `Runner`
contract from `execution-orchestrator`; the orchestrator owns ground state and
lifecycle, this service only executes commands and reports runtime facts.

## Role and dependency

- Spring Boot 3.5 Spring MVC service, external port 8091. It is started with
  `./start-runner.sh`, not by Docker Compose; the orchestrator calls it through
  `host.docker.internal:8091`.
- Gradle dependencies: `implementation(project(":execution-orchestrator"))` for
  `Runner`, commands and models, and `implementation(project(":ecosystem"))` for
  ecosystem/unit definitions.
- Implements the `Runner` model in `LocalDockerRunner`; execution is in
  `LocalDockerRunnerService` (`RunnerService`). The public entry point is
  `./start-runner.sh`, which also creates `~/.radar/ranner/config.yaml`.
- The runner reads unit and step extensions from its local `~/.radar/ranner/cache`,
  re-downloading jars whose SHA-256 hash changed; step resources are extracted
  under `cache/steps/scansteps`.
  synchronized from radar-hub. Docker/macOS is implemented under
  `backend/dockermac`; Docker Windows and Kubernetes are placeholders.
- Uses the mounted Docker socket to inspect containers and run Compose.
- Attaches `radar_tests` to a started ground network.
- Owns **no** ground state or ground history: `GroundStateService` and
  `GroundLifecycleService` live in `execution-orchestrator`.

## Internal API

```text
POST /internal/runner/commands   # RunnerCommand -> RunnerCommandResult
GET  /internal/runner/health    # RunnerHealth

`./start-runner.sh --runner-id=... --central-url=...` saves the runner
configuration and starts the process.
POST /internal/runner/grounds/start
POST /internal/runner/features/run
POST /internal/runner/grounds/stop
```

Commands: `START`, `STOP`, `STATUS`, `LOGS`, `ATTACH_TESTS`; the
orchestrator sends `ecosystem` and `ecosystemUnit`, and this service resolves the
unit to the actual Docker container.

## Structure

```text
com.radar.runner
├── runner                 # LocalDockerRunner, LocalDockerRunnerService, RunnerController
├── dockercompose          # DockerComposeService, HostMountResolver, network linker
├── containerinspector     # docker inspect wrapper
├── groundstatus           # raw RunnerGroundStatus from ecosystem + docker inspect
├── containerlogs          # raw docker logs for one component
├── config                 # LocalRunnerProperties
└── RadarRunnerApplication
```

Key classes:

- `LocalDockerRunner` — metadata model; `LocalDockerRunnerService` creates it
  once with `LocalDockerRunnerDefinition` and executes `RunnerCommand`s.
- `DockerComposeService` — synchronous `docker compose build` + `up -d --wait`,
  or `down`.
- `RunnerStatusService` — returns raw `RunnerComponent` data (state, health,
  image, architecture); display status and elapsed times are built by the
  orchestrator.
- `RunnerUnitLogsService` — `docker logs` for one ecosystem unit; it maps the
unit to its container internally.
- `TestRunnerContainerNetworkLinker` — links `radar_tests` to
  `<ground>-ground_default` and unlinks stale ground networks.

## Compose paths

`DockerComposeService` derives:

```text
composeFile      = /ground/<ecosystem>/docker-compose.yml
projectName      = <ecosystem>-ground
projectDirectory = host ground path (for --project-directory)
```

`--project-directory` resolves host bind mounts; `-p` keeps the project name
stable. Build contexts resolve against the container ground path.

## Build

The Dockerfile uses repository-root context because of the ecosystem and
orchestrator Gradle dependencies:

```bash
docker build -f radar-runner/Dockerfile -t radar-runner:local .
```

## Gotchas

- Docker socket mount is privileged; dev only.
- Compose file metadata (`labels`) and ecosystem unit definitions must stay
  aligned.
- Multiple grounds can run; don't reintroduce a single-ground guard.
- If radar_tests is recreated while a ground is running, restart it and call
  `attachTests` through the orchestrator (or restart the ground).
- Do not add `/api/grounds/**` endpoints here; those belong to the orchestrator.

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
- Persistence entities are `*Entity` classes in an `entity` package. Domain models
  in `model` are plain `@Data` classes and must not contain JPA annotations.
- Use named MapStruct methods: `fromModelToDto`, `fromCreateRequestToModel`,
  `fromUpdateRequestToModel`, `fromModelToEntity`, `fromEntityToModel`, and
  `updateEntityFromModel`.
- Create flow: request → model → entity → save → entity → model → controller DTO.
- Update flow: load entity; request → model; update the loaded entity from the
  model; save; entity → model. Do not copy fields manually.
- Controllers convert models to DTOs only. Do not map request models to entities
  in controllers.
- Call MapStruct methods directly in controllers, for example
  `mapper.fromModelToDto(model)`. Do not add private `toDto` wrapper methods.
- Do not use Project Reactor. No `Mono`, `Flux`, `Mono.fromCallable`,
  `subscribeOn`, `Schedulers`, or Spring MVC endpoints. Use blocking Spring MVC.
