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

# AGENTS.md — radar (`ecosystem-radar`)

This file is the routing and onboarding map for the whole repository. Read it
first, then open the `AGENTS.md` of the relevant project.

The stack is called **radar**. Use `radar` / `radar_*` names consistently.

## Repository projects

| Directory | What it is | Runtime |
| --- | --- | --- |
| `radar-central/` | Main REST API; owns the Postgres schema and Flyway | Spring Boot 3.5, Java 21, JPA, Flyway, `radar_central:local` |
| `ai/` | MCP tool server for local Radar projects | Python, MCP, `radar_ai` |
| `ecosystem/` | Ecosystem models/services and rendering library used by radar-central and radar-runner | Java 21 library, no HTTP service |
| `ecosystem-core-units/` | Unit implementations and unit resources packaged as extension jars | Java 21 library |
| `radar-runner/` | Execution plane: ground sessions, Docker Compose and feature containers | Spring Boot 3.5 MVC, `radar-runner:local` |
| `radar/` | Feature/plan engine and test contracts used by radar-central | Java 21 library |
| `radar-core-steps/` | Versioned scan step implementations and resources | Java 21 library |
| `frontend-vue/` | Vue control-room UI served by nginx | Vue 3, Vite, TypeScript, `radar_frontend_vue` |
| `radar-hub/` | Extension registry and source API; jars/catalogs are generated during its image build | Python 3, standard library, `radar_hub` |
| `cli/` | Python CLI for the radar APIs | Python 3, standard library |
| `docker/` | Compose stack, named volumes and generated grounds | Docker Compose |
| `projects/00000000-0000-0000-0000-000000000001/` | Managed radar-project branch worktrees (base branch ID folder) | Data files |
| `test/` | Test notes; no scripts currently checked in | Markdown |

Root Gradle project (`settings.gradle.kts`) includes:

```text
radar-central, radar-projects, ecosystem, ecosystem-core-units, radar, radar-core-steps,
radar-core-runtimes, radar-feature-executor, radar-runner
```

`ai`, `frontend`, `projects/00000000-0000-0000-0000-000000000001`, `docker` and `test` are outside Gradle.

## Project branch layout

Every project is a Git repository. File IDs stay project-relative:

```text
/<projectId>/<project-relative path>
```

A branch is an explicit parameter (`branchId`, a string ID from `project_branches`) passed through
controllers, services and repositories; there is no request-thread or other ambient branch context.
The physical file is resolved through the shared `ProjectRepository`:

```text
<projectsRoot>/<projectId>/<branchId>/radar/<project-relative path>
```

The `radar/` folder is the fixed content root for Radar files and is hidden from
the UI, IDs and document references. The rest of the branch is free for normal
application source code.

Each branch has a `main` boolean. Local projects have a single writable main branch,
edited directly and without branch UI. GitLab projects may have several main
branches; every GitLab main branch is immutable and changes only by merging a
non-main branch, and GitLab branches are managed in GitLab and changed only by
commit/push of non-main branches. The oldest main branch is the normal Git checkout
(the repository base); other branches are worktrees at `<projectId>/<branchId>`.
Human branch names are labels only. Plan execution history is keyed by
`(planId, branchId)`.

## Dependency direction

```text
radar-central ──> radar_db

ecosystem ──> projects/<project>/<branch>/radar/ecosystems/definitions + radar/ecosystems/resources + unit resources
             renders ~/.radar/runner/ground/<projectId>/<branchId>/radar/rendered_ground (default)

radar-runner ──> :ecosystem (unit rendering)
                                 projects via radar-central REST
                                 ~/.radar/runner/ground/<projectId>/<branchId>/radar/rendered_ground (compose files, default)
                                 host Docker socket

radar ──> project feature/plan/testing core
frontend ──> nginx proxy to radar-central and hub
ai ──> radar-central (projects, files, runs) and radar-hub (catalogs)
```

Important: **ecosystem renders; radar-runner executes.** radar-central delegates
ground start/stop and feature runs to the runner's internal HTTP API. Do not put
Docker start/stop logic into ecosystem or radar. Do not make ecosystem depend on
the runner.

## Quick task routing

| Task | Go to |
| --- | --- |
| MCP tools, local project operations, harness setup | `ai/AGENTS.md` |
| Ecosystem JSON, units, facilities, generated compose | `ecosystem/AGENTS.md` + `projects/00000000-0000-0000-0000-000000000001/AGENTS.md` |
| Docker Compose execution, container inspection/logs, test-runner network link | `radar-runner/AGENTS.md` |
| Feature files, feature language parser, step library, database/Kafka steps | `radar/AGENTS.md` + `projects/00000000-0000-0000-0000-000000000001/AGENTS.md` |
| Feature plans / sequential ground + feature execution | `radar/AGENTS.md` + `projects/00000000-0000-0000-0000-000000000001/AGENTS.md` |
| Projects, units/steps libraries, plans/features, AI/MCP page, settings, frontend routing | `frontend-vue` source |
| CLI commands, project scaffolding, `start-cli.sh` | `cli/README.md` |
| Compose services, ports, volumes, startup order | `docker/AGENTS.md` |

## Runtime topology

Compose project is `radar`; network is `radar_default`.

| Service | Host port | URL |
| --- | --- | --- |
| `radar_frontend_vue` | 8092 | `http://localhost:8092/` |
| `radar_hub` | 8098 | `http://localhost:8098/extensions/` |
| `radar_central` | 8090 | `http://localhost:8090/api/...` |
| `radar-runner` (host process) | 8091 | `http://localhost:8091/internal/runner/...` |
| `radar_mcp_server` | 8097 | `http://localhost:8097/mcp` |
| `radar_db` | 5434 | Postgres `radar`/`radar`/`radar` |

Frontend nginx routes:

```text
/               -> Vue SPA (frontend-vue)
/api/           -> radar-central
/launcher-api/  -> radar-central
/tests-api/     -> radar-central
```

## Primary flows

Grounds are created only by plan execution. There is no separate ground control
plane; `radar-central` drives the runner directly:

```text
POST /api/feature/plan/start?planId=...&branchId=...
  -> runner /internal/runner/grounds/start {branchId, ecosystemId}
  -> runner /internal/runner/features/run {groundId, branchId, featureId}
  -> runner /internal/runner/grounds/stop
```

### Run a feature

```text
feature executor reads the selected feature and project tests resources through radar-central
  -> parses radar scenarios (English syntax)
  -> matches imported steps from radar-core-steps/src/scansteps/<family>/<step>/version_<x>/resources/definition.yaml
  -> executes database/Kafka steps
  -> returns per-scenario/per-step PASSED/FAILED/SKIPPED
```

Endpoints:

```text
GET  /api/feature/catalog
GET  /api/scansteps/steps
```

Feature-specific ecosystems are `radar-database`, `radar-http`, `radar-kafka`,
`radar-redis`, `radar-mongodb`, `radar-chromium`, `radar-grpc`, `radar-mysql`,
`radar-mailpit`, `radar-docker-service`, `radar-ftp`, `radar-s3` and `vault`; `radar-selftesting` remains as a combined
all-in-one ground. The plan uses the dedicated ecosystems so each feature starts the
minimum stack. Every product unit and runtime must have a self-test feature, and every
self-test feature must be listed in `radar-full-regression.yaml`; see
`documentation/standard/extension_versioning.md`.

### MCP harnesses

```text
external AI harness -> radar_mcp_server -> radar-central REST / radar-hub REST
```

The MCP server has no LLM, provider token, database connection or user session.
It exposes typed tools for local projects, files, catalogs, plan runs and project READMEs,
plus workflow instructions and a prompt for building a microservice image and testing it
through Radar. There is no Celery, Redis, Elasticsearch or RAG pipeline in the stack.

## Common commands

Run compose from `docker/`:

```bash
cd docker

# full stack
docker compose up -d --build

# rebuild one service
docker compose up -d --build --force-recreate radar_central

# stop everything
docker compose down
```

Build/compile from repository root:

```bash
./gradlew :ecosystem:compileJava
./gradlew :radar-runner:compileJava
./gradlew :radar:compileJava

# extension artifacts for local inspection (generated, git-ignored)
./radar-hub/scripts/build.sh

# radar CLI (run one command, no build)
./start-cli.sh ecosystem ls
```

If the wrapper is unavailable, use the Docker Gradle image:

```bash
docker run --rm -u "$(id -u):$(id -g)" \
  -e GRADLE_USER_HOME=/tmp/gradle-home \
  -v "$PWD":/src -w /src gradle:8.14-jdk21 \
  gradle --no-daemon :radar:compileJava
```

Rebuild images when Java source or baked resources change. Extension jars and
catalogs are generated by the `radar-hub` image build from the same source.
Mounted test/ecosystem files do not require an image rebuild.

## Self-testing flow

```bash
curl -X POST 'http://localhost:8092/tests-api/api/feature/plan/start?planId=/00000000-0000-0000-0000-000000000001/tests/plans/prod/radar-full-regression.yaml&branchId=00000000-0000-0000-0000-000000000011'
```

## Invariants

- Only `radar-central` runs Flyway. Never add Flyway/migrations to other Java services.
- `radar-central` owns JPA schema; other JPA entities must match it.
- No Celery, Redis, Elasticsearch or document indexing in the radar stack itself; Redis exists
  only as a test unit. The only AI-facing runtime is the MCP server (`radar_mcp_server`);
  it stays deterministic and never calls an LLM.
- Do not commit generated artifacts or large binaries. In particular:
  - `radar-hub/extensions/**` (extension jars and catalogs) is generated inside the
    `radar-hub` image and synced into the `builtin` layer of the `radar_extensions`
    volume; it is git-ignored; the only allowed tracked JARs are the Gradle wrapper
    JARs;
  - no build output, archives, DB dumps, caches, virtual environments or
    `node_modules`;
  - any new image, binary or file larger than 1 MiB requires an explicit question
    to the user and affirmative confirmation before `git add`. Existing tracked
    images/fonts are grandfathered. See
    `documentation/standard/extension_versioning.md`.
- Do not commit `docker/dbdata`, `docker/ground/*`, `.env`, or real credentials.
- Java projects: no Mono/Flux/WebFlux; direct mapper calls in controllers; no `toDto` wrappers.
- Do not add defensive null/blank checks for values that the type, API contract or database schema already guarantees; validate only where absence is real domain state. Required parameters fail with a runtime exception, never silent fallback/defaults.
- Identifiers are strings everywhere. Java models, DTOs, entities and API parameters use `String`; Postgres ID columns use `VARCHAR(36)`. Never declare `java.util.UUID` as a field, parameter, response type or database column. When a new ID is needed, generate it with `UUID.randomUUID().toString()`.
- File-backed entity IDs are exact project-relative paths with a leading slash: `/<projectId>/<relative path>`, for example `/00000000-0000-0000-0000-000000000001/tests/features/mysql.rfl`, `/00000000-0000-0000-0000-000000000001/tests/plans/dev/radar-mysql-testing.yaml` and `/00000000-0000-0000-0000-000000000001/ecosystems/definitions/radar-mysql.json`. Resolve them with `ProjectRepository.file(id, branchId)`; never add scopes or alias IDs. The repository resolves these public paths below the fixed hidden `radar/` folder of the branch. Inside project documents (`.rfl`, plan `.yaml`, ecosystem JSON, resources) file references are project-relative with a leading slash and no project id, for example `/tests/resources/radar/db/radar-db-connection.yaml`, `/tests/features/mysql.rfl` and `/ecosystems/resources/http/get-user.json`; the document loader prepends the project id. Project resources are served by the unified `/api/project-resources` controller for both `/tests/resources` and `/ecosystems/resources`; files use full `resourceId` plus `branchId`, while lists use the folder resourceId.
- Java projects: no records (`@Data` models); persistence annotations live on `*Entity`; MapStruct named mapper methods; request→model→entity for creates, request→model→loaded entity for updates; controllers map models to DTOs, services never depend on DTOs.
- Docker socket mount on `radar-runner` is privileged; dev only. radar-central has no Docker access.
- Do not reintroduce removed domain-specific ecosystems or fixtures.
- Feature files and step definitions are English-only.
- Feature scenarios may use `Before every feature:`/`Background:` for setup; it runs before each scenario.
- Put a feature `Aliases:` block after the `Feature:` description; `$alias` values are expanded before parsing.
- Keep every physical scenario/step line at 120 characters or less. Split long
  steps on deeper-indented continuation lines at natural clause boundaries; the
  parser joins them with one space.
- Write step instructions as short, human-readable clauses with quoted
  resources, connection paths and values. Avoid long single-line paths.
- Database step connections are explicit YAML paths under `projects/00000000-0000-0000-0000-000000000001/radar/tests/resources`.
- Nginx resolves backend service names dynamically through Docker DNS. If proxy
  routes still look stale after unusual container changes, recreate
  `radar_frontend_vue`.
- The runner intentionally keeps one active ground and runs one feature at a time; concurrent grounds are not supported yet.
- Step names are prefixed with their family: `body-`, `chromium-`, `http-`, `json-`,
  `kafka-`, `redis-`, `sql-database-`, `vault-`, `xml-`.
- Shared step helpers (connections, clients, resource readers) live under
  `facility/<family>/`; step packages hold only model, repository and service.
- Units are versioned: each version has its own classes under
  `unit/<unit>/version_<x>/` and its own resources under
  `units/<type>/version_<x>/`; `version` is mandatory in ecosystem JSON.
- Extension versions use `<product-version>X<adapter-version>`, for example
  `1.35.1X1.0` or `17X1.0`. X is uppercase and accepted by the import grammar; it is
  an exact-match identifier, not a SemVer range. Drivers and client versions stay in
  library `dependencies`. The full contract and current mapping are in
  `documentation/standard/extension_versioning.md`.
- Steps are versioned the same way (`scansteps/<family>/<step>/version_<x>/`);
  each feature imports every step package + version it uses. A package + version pair
  may be imported once per feature; different target versions can coexist in one
  feature, as PostgreSQL `12X1.0` and `17X1.0` do in `database-mixed.rfl`.
- Step packages are free-form identifiers resolved from `definition.yaml`; radar's
  shipped steps use `radar.core.<family>.<step>`, custom packages (e.g.
  `example.component@1.0.0X1.0`) are allowed.
- Every product listed in the units and runtimes catalogs has a dedicated self-test
  ecosystem and feature in `projects/00000000-0000-0000-0000-000000000001/`; every
  self-test feature is included in `radar-full-regression.yaml`.

## Current state

- Projects: `/projects` inside the `radar_projects` Docker volume; imported from Git and never mounted from the host. `radar-project` is seeded from the image and is built in. Local project listing and creation do not require a user session; MCP sees all local projects.
- Project catalogs: features, plans and ecosystems carry a `projectId`; tables
  support project filtering and show the owning project.
- Settings: `/settings`; General, Runners, Account, Editor themes and Appearance tabs. The
  top-right profile name opens Account settings.
- Ecosystems: `radar-database`, `radar-http`, `radar-kafka`,
  `radar-redis`, `radar-mongodb`, `radar-chromium`, `radar-grpc`, `radar-mysql`,
  `radar-mailpit`, `radar-docker-service`, `radar-ftp`, `radar-s3`, `vault`, plus the combined `radar-selftesting`.
- Self-testing features live directly under `projects/00000000-0000-0000-0000-000000000001/radar/tests/features/*.rfl`.
- No Gradle/JUnit test suites are checked in; use those features or the plan.
- Full plan: `projects/00000000-0000-0000-0000-000000000001/radar/tests/plans/prod/radar-full-regression.yaml`;
  it runs every self-testing feature. `prod/radar-minmal-regression.yaml` is the Kafka, MySQL
  and Chromium subset; the remaining focused plans live under `tests/plans/dev/`.
- CLI: `./start-cli.sh <group> <command>`; docs at `cli/README.md` and the F.A.Q. tab (`/faq#cli`).
- AI: `/ai/mcp` connects an external harness to the local MCP server at `http://localhost:8097/mcp`.
