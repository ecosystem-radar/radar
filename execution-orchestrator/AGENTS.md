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

# execution-orchestrator — AGENTS.md

Control plane for ground state and lifecycle. It owns what grounds exist, their
state and component status, and delegates execution to registered runners.

## Role and dependency

- Spring Boot 3.5 Spring MVC service (`radar_execution_orchestrator`, host 8095).
- **No Docker access.** No Docker socket, no Compose, no ecosystem rendering.
- Owns:
  - `GroundStateService` — state/timestamps and last `GroundStatus` per ground,
    including unit/component statuses;
  - `GroundLifecycleService` — start/stop/attach orchestration;
  - `GroundStatusService` — turns raw runner components into the public
    `GroundStatus` (component statuses, elapsed/up-in, table).
- Defines `Runner` (concrete name, endpoint, definition, status), the
  `RunnerDefinition` interface (shared type/capabilities/description linked to a
  `RunnerService`), and the command/result/health/status models.
- `RunnersRegistry` keeps concrete `Runner` objects in its repository, finds a
  runner, sends commands through the cached runner object and polls health.
  Commands are serialized per runner so concurrent requests do not enter one
  runner at the same time.
- `RunnerCommand` uses radar terminology: `ecosystem` and `ecosystemUnit`;
  container names are resolved inside the runner implementation.
- `LocalDockerRunnerService` in `docker-compose-local-runner` implements the
  `RunnerService` contract; future Kubernetes runners implement the same
  interfaces.

**Direction:** runners depend on this contract; the orchestrator never depends on
a concrete runner. Remote runners are called through `HttpRunner`.

## Public API

Public API:

```text
POST /api/grounds/{ground}/start?async=true
POST /api/grounds/{ground}/stop
POST /api/grounds/{ground}/attachTests
GET  /api/grounds/{ground}/status
GET  /api/grounds/{ground}/units/{unit}/logs?tail=250
```

Runner registry/future callbacks:

```text
GET  /api/runners
GET  /api/runners/{id}/health
POST /api/runners/{id}/poll
POST /api/runners/register
POST /api/runners/{id}/heartbeat
```

## Structure

```text
com.ecosystems.orchestrator
├── runners
│   ├── model/Runner            # registered runner interface
│   ├── model/RunnerDefinition  # type/capabilities/description + RunnerService
│   ├── model                   # commands, results, health, raw status
│   ├── repository              # in-memory runners
│   ├── service/RunnerService   # execution protocol
│   ├── service/RunnersRegistry # register/find/execute/poll runners
│   ├── controller              # runner API
│   └── runner/http
│       ├── model               # HttpRunner, HttpRunnerDefinition
│       └── service             # HttpRunnerService (creates and executes runners)
├── ground
│   ├── model                   # state, snapshots, status, logs
│   ├── service                 # state, lifecycle, status
│   ├── controller              # grounds API
│   └── exception
└── config
```

## Runner contract

```java
public interface Runner {
    String getName();
    String getEndpoint();
    RunnerDefinition getDefinition();
    String getStatus();
    Instant getRegisteredAt();
    Instant getLastSeenAt();
}
```

A `Runner` is the registered object stored in the repository and contains only
metadata. Execution lives in the `RunnerService` linked from its definition;
`RunnersRegistry` delegates commands through
`runner.getDefinition().getRunnerService()`:

```text
Runner        = name + endpoint + RunnerDefinition + status/timestamps
RunnerDefinition = type + capabilities + description + RunnerService
RunnerService = execute(runner, command) + health(runner)
```

`HttpRunnerService` creates HTTP runners and implements the HTTP execution
protocol. `RunnersRegistry` stores them in `RunnerRepository`, including the
default runner registered at startup. Future runner types provide their own
`RunnerDefinition` + `RunnerService` without changing the registry.

`RunnerCommand` actions: `START`, `STOP`, `STATUS`, `LOGS`, `ATTACH_TESTS`; fields: `ecosystem`, `ecosystemUnit`, `tail`.
`START` is expected to include attaching `radar_tests` to the ground network.
`STATUS` returns raw `RunnerComponent` data only; the orchestrator adds display
state and timings.

Default runner registration comes from:

```text
RUNNER_URL  (default http://radar-local-runner:8080)
RUNNER_ID   (default local-docker)
RUNNER_TYPE (default local-docker)
```

## Build

```bash
./gradlew :execution-orchestrator:compileJava
docker build -f execution-orchestrator/Dockerfile -t radar_execution_orchestrator:local .
```

## Gotchas

- Do not add Docker/Compose dependencies here; delegate to a `Runner`.
- Ground state is in-memory for now; a future persistent repository belongs in
  this module.
- The runner contract is a JSON boundary; keep models serializable and
  backward-compatible.
- `Radar tests` obtains ground status through this service, so the public API
  must stay compatible.
