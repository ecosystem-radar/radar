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

# docker-compose-console — AGENTS.md

Owns Docker Compose lifecycle, status and container logs for generated grounds.

## Role and dependency

- Spring Boot 3.5 Spring MVC service (`radar_docker_console`, host 8095).
- Gradle dependency: `implementation(project(":ecosystem"))`.
- Adding a new ecosystem unit type requires rebuilding `radar_docker_console`,
  not just `radar_ecosystem`, because the unit registry is baked into this image.
- Reads ecosystem definitions through `EcosystemService`.
- Reads generated grounds from `/ground` (host `docker/ground`).
- Uses the mounted Docker socket to inspect containers and run Compose.
- Attaches `radar_tests` to a started ground network.

**Direction:** docker-compose-console depends on ecosystem, never the reverse.

## Endpoints

```text
POST /api/grounds/{ground}/start?async=true
POST /api/grounds/{ground}/stop
POST /api/grounds/{ground}/attachTests
GET  /api/grounds/{ground}/status
GET  /api/grounds/{ground}/containers/{container}/logs?tail=250
```

Ground listing is served by ecosystem at `GET /api/grounds`.

## Structure

```text
com.dockerconsole
├── dockercompose/model, service
├── groundlifecycle
│   ├── controller, model, service
│   └── exceptions
├── groundstate/model, service
├── groundstatus/model, mapper, service, controller
├── containerlogs/model, mapper, service, controller
├── dockercontainer/model, service
├── config
└── exceptions
```

Key classes:

- `DockerComposeService` — synchronous `docker compose build` + `up -d --wait`,
  or `down`.
- `GroundLifecycleService` — state transitions and status logging.
- `GroundStatusService` — builds `GroundStatus` from ecosystem unit definitions
  and Docker inspection.
- `ContainerLogsService` — `docker logs` for one container.
- `TestRunnerContainerNetworkLinker` — `docker network connect
  <ground>-ground_default radar_tests`.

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

The Dockerfile uses repository-root context because of the ecosystem Gradle
dependency:

```bash
docker build -f docker-compose-console/Dockerfile -t radar_docker_console:local .
```

## Gotchas

- Docker socket mount is privileged; dev only.
- Compose file metadata (`labels`) and ecosystem unit definitions must stay
  aligned.
- Multiple grounds can run; don't reintroduce a single-ground guard.
- If radar_tests is recreated while a ground is running, restart it and call
  attachTests (or restart the ground).
- No list endpoint here; do not duplicate ecosystem parsing.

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
