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
| `ai/` | FastAPI agent server (SSE), factory workflow and MCP server | Python, FastAPI, LangChain, LangGraph, MCP, `radar_ai` |
| `ecosystem/` | Ecosystem models/services and rendering library used by radar-central and radar-runner | Java 21 library, no HTTP service |
| `ecosystem-core-units/` | Unit implementations and unit resources packaged as extension jars | Java 21 library |
| `execution-orchestrator/` | Ground state/lifecycle, runner registry; delegates execution to runners, no Docker | Spring Boot 3.5 MVC, `radar_execution_orchestrator:local` |
| `radar-runner/` | Execution plane: Docker Compose lifecycle and `LocalDockerRunner` | Spring Boot 3.5 MVC, `radar-runner:local` |
| `radar/` | Feature/plan engine and test contracts used by radar-central | Java 21 library |
| `radar-core-steps/` | Versioned scan step implementations and resources | Java 21 library |
| `frontend-vue/` | Vue control-room UI served by nginx | Vue 3, Vite, TypeScript, `radar_frontend_vue` |
| `radar-hub/` | Unit/step extension registry, packaged jars and source API | Python 3, standard library, `radar_hub` |
| `cli/` | Python CLI for the radar APIs | Python 3, standard library |
| `docker/` | Compose stack, named volumes and generated grounds | Docker Compose |
| `projects/00000000-0000-0000-0000-000000000001/` | Built-in project branch worktrees (main branch UUID folder) | Data files |
| `test/` | Curl smoke scripts | Bash |

Root Gradle project (`settings.gradle.kts`) includes:

```text
radar-central, ecosystem, radar, execution-orchestrator, radar-runner
```

`ai`, `frontend`, `projects/00000000-0000-0000-0000-000000000001`, `docker` and `test` are outside Gradle.

## Project branch layout

Every project is a Git repository. File IDs stay project-relative:

```text
/<projectId>/<project-relative path>
```

A branch is an explicit context (`branchId`, a UUID from `project_branches`), and the
physical file is resolved through the shared `ProjectRepository`:

```text
<projectsRoot>/<projectId>/<branchId>/<project-relative path>
```

`projects.main_branch_id` points at the immutable main branch row. Main is a normal
Git checkout at `<projectId>/<mainBranchId>`; every other branch is a worktree at
`<projectId>/<branchId>`. Human branch names are labels only. Local projects have
one optional extra branch, merged automatically into main and then removed; GitLab
branches are managed in GitLab and changed only by commit/push of non-main branches.
Plan execution history is keyed by `(planId, branchId)`.

## Dependency direction

```text
radar-central ──> radar_db
ai ──> radar_db (LangGraph checkpoints), ecosystem REST, execution orchestrator, the user's LLM provider

ecosystem ──> projects/00000000-0000-0000-0000-000000000001/ecosystems + ecosystem unit resources
             writes docker/ground/<eco>

execution-orchestrator ──> runner contract only (no Docker, no ecosystem rendering)
radar-runner ──> :execution-orchestrator (runner contract)
                                 :ecosystem (unit registry)
                                 projects/00000000-0000-0000-0000-000000000001/ecosystems (definitions)
                                 docker/ground (compose files)
                                 host Docker socket
                                 radar_tests (network attachment)

radar ──> projects/00000000-0000-0000-0000-000000000001/tests + docker/ground + self-testing DB
frontend ──> nginx proxy to ecosystem, execution-orchestrator, radar, radar-central
```

Important: **ecosystem renders; radar-runner executes; the
execution-orchestrator owns state and lifecycle.** Do not put Docker start/stop
logic into ecosystem or the orchestrator. Do not make ecosystem depend on the
runner.

## Quick task routing

| Task | Go to |
| --- | --- |
| Chat sessions/transcripts, provider settings | `radar-central/AGENTS.md` |
| Agent server, factory workflow, MCP tools, LLM provider, LangGraph | `ai/AGENTS.md` |
| Ecosystem JSON, units, facilities, generated compose, `createGround` | `ecosystem/AGENTS.md` + `projects/00000000-0000-0000-0000-000000000001/AGENTS.md` |
| Start/stop a ground, ground state/lifecycle, runner registry | `execution-orchestrator/AGENTS.md` |
| Docker Compose execution, container inspection/logs, test-runner network link | `radar-runner/AGENTS.md` |
| Feature files, feature language parser, step library, database/Kafka steps | `radar/AGENTS.md` + `projects/00000000-0000-0000-0000-000000000001/AGENTS.md` |
| Feature plans / sequential ground + feature execution | `radar/AGENTS.md` + `projects/00000000-0000-0000-0000-000000000001/AGENTS.md` |
| Ground/Test/Scan plans/Steps library/AI console, frontend routing | `frontend-vue` source |
| CLI commands, project scaffolding, `start-cli.sh` | `cli/README.md` |
| Compose services, ports, volumes, startup order | `docker/AGENTS.md` |
| Curl smoke scripts | `test/AGENTS.md` |

## Runtime topology

Compose project is `radar`; network is `radar_default`.

| Service | Host port | URL |
| --- | --- | --- |
| `radar_frontend_vue` | 8092 | `http://localhost:8092/` |
| `radar_hub` | 8098 | `http://localhost:8098/extensions/` |
| `radar_central` | 8090 | `http://localhost:8090/api/...`, `/graphql`, `/graphiql` |
| `radar_tests` | 8094 | `http://localhost:8094/` |
| `radar_execution_orchestrator` | 8095 | `http://localhost:8095/` |
| `radar-runner` | internal | `http://host.docker.internal:8091:8080/` |
| `radar_mcp_server` | 8097 | `http://localhost:8097/mcp` |
| `radar_db` | 5434 | Postgres `radar`/`radar`/`radar` |

Frontend nginx routes:

```text
/               -> Vue SPA (frontend-vue)
/api/           -> radar-central
/launcher-api/  -> ecosystem
/orchestrator-api/ -> execution-orchestrator
/tests-api/     -> radar_tests
```

## Primary flows

### Create and run a ground

1. `POST http://localhost:8090/api/ecosystems/{eco}/createGround`
   — ecosystem reads `projects/00000000-0000-0000-0000-000000000001/ecosystems/{eco}/{eco}.json`, copies unit
   templates, and writes `docker/ground/{eco}`.
2. `POST http://localhost:8095/api/grounds/{eco}/start`
   — the execution-orchestrator records `STARTING`, asks its registered runner to
   run `docker compose build` + `up -d --wait`, then the local runner attaches
   `radar_tests` to `<eco>-ground_default`.
3. `GET http://localhost:8095/api/grounds/{eco}/status`
   — the orchestrator asks the runner for raw component data and builds the
   public status/table from its own state.
4. `GET http://localhost:8095/api/grounds/{eco}/units/{unit}/logs`
   — container logs.
5. `POST http://localhost:8095/api/grounds/{eco}/stop`.

`GET http://localhost:8095/api/grounds` lists runner ground status.

### Run a feature

```text
radar_tests reads projects/00000000-0000-0000-0000-000000000001/tests/features/**
  -> parses radar scenarios (English syntax)
  -> matches imported steps from radar/src/main/resources/scansteps/<family>/<step>/version_<x>/definition.yaml
  -> executes database/GraphQL/Kafka steps
  -> returns per-scenario/per-step PASSED/FAILED/SKIPPED
```

Endpoints:

```text
GET  /api/feature/features
GET  /api/feature/catalog
POST /api/feature/run?featureId=...
GET  /api/scansteps/steps
```

Feature-specific ecosystems are `radar-database`, `radar-graphql`, `radar-http`,
`radar-kafka`, `radar-redis` and `radar-mongodb`; `radar-selftesting` remains as a combined
all-in-one ground.
The plan uses the dedicated ecosystems so each feature starts the minimum stack.

### Chat / indexing

```text
browser -> frontend /agent-api -> radar_agent_server (SSE)
radar-central stores the session, transcript and the user's provider settings
radar_agent_server -> ecosystem REST + execution orchestrator + the user's LLM provider
```

There is no Celery, Redis, Elasticsearch or RAG pipeline in the stack.

## Common commands

Run compose from `docker/`:

```bash
cd docker

# full stack
docker compose up -d --build

# ground/test UI stack (also starts radar-central because frontend depends on it)
docker compose up -d --build --force-recreate \
  radar-runner radar_execution_orchestrator radar_tests radar_frontend_vue

# rebuild one service
docker compose up -d --build --force-recreate radar_tests

# stop everything
docker compose down
```

Build/compile from repository root:

```bash
./gradlew :ecosystem:compileJava
./gradlew :execution-orchestrator:compileJava
./gradlew :radar-runner:compileJava
./gradlew :radar:compileJava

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

Rebuild images when Java source or baked resources change. Mounted test/ecosystem
files do not require an image rebuild.

## Self-testing flow

```bash
curl -X POST http://localhost:8090/api/ecosystems/radar-selftesting/createGround
curl -X POST 'http://localhost:8095/api/grounds/radar-selftesting/start?async=true'
curl http://localhost:8095/api/grounds/radar-selftesting/status
curl -X POST 'http://localhost:8094/api/feature/run?featureId=/00000000-0000-0000-0000-000000000001/tests/features/radar/database.rfl'
curl -X POST 'http://localhost:8094/api/feature/run?featureId=/00000000-0000-0000-0000-000000000001/tests/features/radar/graphq.rfl'
curl -X POST 'http://localhost:8094/api/feature/run?featureId=/00000000-0000-0000-0000-000000000001/tests/features/radar/http.rfl'
curl -X POST 'http://localhost:8094/api/feature/plan/run?planId=/00000000-0000-0000-0000-000000000001/tests/plans/radar/radar-full-testing.yaml'
curl -X POST http://localhost:8095/api/grounds/radar-selftesting/stop
```

## Invariants

- Only `radar-central` runs Flyway. Never add Flyway/migrations to other Java services.
- `radar-central` owns JPA schema; other JPA entities must match it.
- No Celery, Redis, Elasticsearch or document indexing in the radar stack itself; Redis exists
  only as a test unit. The only AI runtime is
  the agent server (`radar_agent_server`).
- Do not commit `docker/dbdata`, `docker/ground/*`, `.env`, or real credentials.
- Java projects: no Mono/Flux/WebFlux; direct mapper calls in controllers; no `toDto` wrappers.
- Do not add defensive null/blank checks for values that the type, API contract or database schema already guarantees; validate only where absence is real domain state. Required parameters fail with a runtime exception, never silent fallback/defaults.
- File-backed entity IDs are exact project-relative paths with a leading slash: `/<projectId>/<relative path>`, for example `/00000000-0000-0000-0000-000000000001/tests/features/radar/mysql.rfl`, `/00000000-0000-0000-0000-000000000001/tests/plans/radar/radar-mysql-testing.yaml` and `/00000000-0000-0000-0000-000000000001/ecosystems/radar-mysql/radar-mysql.json`. Resolve them with `ProjectRepository.file(id)`; never add scopes or alias IDs. Inside project documents (`.rfl`, plan `.yaml`, test-step resources) file references are project-relative with a leading slash and no project id, for example `/tests/resources/radar/db/radar-db-connection.yaml` and `/tests/features/radar/mysql.rfl`; the document loader prepends the project id.
- Java projects: no records (`@Data` models); persistence annotations live on `*Entity`; MapStruct named mapper methods; request→model→entity for creates, request→model→loaded entity for updates; controllers map models to DTOs, services never depend on DTOs.
- Docker socket mount on `radar-runner` is privileged; dev only. The execution-orchestrator has no Docker access.
- Do not reintroduce removed domain-specific ecosystems or fixtures.
- Feature files and step definitions are English-only.
- Feature scenarios may use `Before every feature:`/`Background:` for setup; it runs before each scenario.
- Put a feature `Aliases:` block after the `Feature:` description; `$alias` values are expanded before parsing.
- Keep every physical scenario/step line at 120 characters or less. Split long
  steps on deeper-indented continuation lines at natural clause boundaries; the
  parser joins them with one space.
- Write step instructions as short, human-readable clauses with quoted
  resources, connection paths and values. Avoid long single-line paths.
- Database step connections are explicit YAML paths under `projects/00000000-0000-0000-0000-000000000001/tests/resources`.
- Nginx resolves backend service names dynamically through Docker DNS. If proxy
  routes still look stale after unusual container changes, recreate
  `radar_frontend_vue`.
- If `radar_tests` is recreated while a ground is already running, restart it and call
  `POST /api/grounds/<ground>/attachTests` (or restart the ground). A Java process
  can retain a failed DNS/connection result from before the network attachment.
- One running ground per ecosystem is enough; multiple grounds are permitted.
- Step names are prefixed with their family: `body-`, `chromium-`, `graphql-`, `http-`, `json-`,
  `kafka-`, `redis-`, `sql-database-`, `xml-`.
- Shared step helpers (connections, clients, resource readers) live under
  `facility/<family>/`; step packages hold only model, repository and service.
- Units are versioned: each version has its own classes under
  `unit/<unit>/version_<x>/` and its own resources under
  `units/<type>/version_<x>/`; `version` is mandatory in ecosystem JSON.
- Steps are versioned the same way (`scansteps/<family>/<step>/version_<x>/`);
  each feature imports every step package + version it uses, and one step
  package can only be imported at one version per feature.
- Step packages are free-form identifiers resolved from `definition.yaml`; radar's
  shipped steps use `radar.core.<family>.<step>`, custom packages (e.g.
  `example.component`) are allowed.

## Current state

- Projects: `/projects` inside the `radar_projects` Docker volume; imported from Git and never mounted from the host. `radar-project` is seeded from the image and is built in.
- Project catalogs: features, plans and ecosystems carry a `projectId`; tables
  support project filtering and show the owning project.
- Settings: `/settings`; General, Account, Tokens, Editor themes and Appearance tabs. The Tokens tab
  stores the user's provider URL + OpenAPI token. The top-right profile name
  opens Account settings.
- Ecosystems: `radar-database`, `radar-graphql`, `radar-http`, `radar-kafka`,
  `radar-redis`, `radar-mongodb`, plus the combined `radar-selftesting`.
- Self-testing features: `projects/00000000-0000-0000-0000-000000000001/tests/features/radar/database.rfl`,
  `graphq.rfl`, `http.rfl`, `kafka.rfl`, `redis.rfl`,
  `mongodb.rfl`, and `assertions.rfl`.
- No Gradle/JUnit test suites are checked in; use those features or the plan.
- Full plan: `projects/00000000-0000-0000-0000-000000000001/tests/plans/radar/radar-full-testing.yaml`; it switches
  SQL, GraphQL, HTTP, Kafka and Redis ecosystems per feature, followed by general
  JSON/XML assertions.
- CLI: `./start-cli.sh <group> <command>`; docs at `cli/README.md` and the F.A.Q. tab (`/faq#cli`).
- AI: `/chat-console` streams the factory over SSE; the same factory is available to external agents over MCP at `http://localhost:8097/mcp`.
