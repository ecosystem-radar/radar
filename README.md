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

# radar

**Define a stack in JSON, launch it as an isolated Docker environment, test it in plain English.**

[![License: Apache 2.0](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![Docker Compose](https://img.shields.io/badge/Docker-Compose%20v2-2496ED?logo=docker&logoColor=white)](https://docs.docker.com/compose/)
[![Java 21](https://img.shields.io/badge/Java-21-orange.svg)](https://openjdk.org/projects/jdk/21/)
[![Python 3.12](https://img.shields.io/badge/Python-3.12-3776AB?logo=python&logoColor=white)](https://www.python.org/)

radar is a **local control room for service ecosystems**. Describe the services you need — a PostgreSQL
database, a REST API, a GraphQL endpoint, a Kafka broker, even a Chromium browser — in a small JSON file.
radar turns that definition into a reproducible Docker Compose stack running on its own isolated network
(a *ground*), and gives you a web UI, a CLI and a REST API to launch it, inspect it and test it.

![Define a stack, launch it, test it](frontend/faq-images/define-launch-test.svg)

## Why radar

- **Reproducible by design.** The ecosystem JSON is the single source of truth; every teammate and CI run
  gets the same stack.
- **Isolated grounds.** Each ecosystem runs on its own Docker network, so databases and queues never clash
  with your other projects — and it is safe to break them.
- **Tests in plain English.** Features written in radar scenario language — close to human language —
  drive HTTP, GraphQL, SQL and Kafka steps, with JSON and XML assertions, against the ground you just launched.
- **One command, whole stack.** Postgres, the Java services, the frontend, the AI agent server and the MCP
  server all start with a single `docker compose up`.
- **Nothing to install.** Java, Python and Node are not required to run radar — everything runs in Docker.
- **Your own LLM.** The optional AI console and MCP server use an OpenAI-compatible provider that you
  configure yourself; no keys are shipped with the project.

## Concepts

| Concept       | What it means                                                                                          |
| ------------- | ------------------------------------------------------------------------------------------------------ |
| **Ecosystem** | A JSON file listing the services (units) you want, plus their resources (requests, schemas, fixtures). |
| **Unit**      | A reusable service blueprint — PostgreSQL, Kafka, GraphQL server, REST server, Chromium, router.       |
| **Ground**    | A running ecosystem: an isolated Docker network with generated containers, ports and volumes.          |
| **Feature**   | A `.feature` file in radar scenario language — close to human language — with steps that call and assert against a ground. |
| **Plan**      | An ordered list of features and the ecosystems they need, executed one after another.                  |
| **Project**   | A folder with ecosystems, features, plans and test resources. `radar-project` is built in.             |

## Quick start on macOS

### Requirements

- macOS on Apple Silicon or Intel — both are supported natively.
- [Docker Desktop for Mac](https://www.docker.com/products/docker-desktop/) with **Docker Compose v2**
  (`docker compose`, not the legacy `docker-compose`).
- Free ports: `5434`, `8090`, `8092`–`8095` and `8097`.
- A few GB of free disk space for images.

### 1. Install Docker Desktop

1. Download Docker Desktop for **Apple Silicon** or **Intel** from
   <https://www.docker.com/products/docker-desktop/>.
2. Open the `.dmg`, drag Docker to **Applications**, launch it and accept the terms.
3. Wait until Docker Desktop reports **Docker Desktop is running**, then verify:

   ```bash
   docker --version
   docker compose version
   ```

> If `docker compose` is not recognised, update Docker Desktop — radar needs Compose v2.

### 2. Get the code

```bash
git clone https://github.com/rikard-berg/ecosystem-radar.git
cd ecosystem-radar
```

Prefer SSH? Use `git clone git@github.com:rikard-berg/ecosystem-radar.git`.

### 3. Start the stack

```bash
cd docker
docker compose up -d --build
```

The first run downloads the base images and builds the Java and Python services, so expect a few minutes.
When it finishes, check that everything is up:

```bash
docker compose ps
```

### 4. Open the control room

Visit **<http://localhost:8092>**.

1. The **Grounds** page opens with the built-in `radar-project`.
2. Select `radar-selftesting` and press **Start ecosystem**.
3. Watch components come up; click any component to open its live logs.
4. Explore **Projects**, **Ecosystems**, **Eco units**, **Features**, **Scan plans**, **Steps library**,
   **AI console**, **Settings** and **F.A.Q.** from the sidebar.

### 5. Run your first tests

From the repository root, the CLI drives the same APIs as the UI (plain Python 3, no dependencies):

```bash
./start-cli.sh ecosystem start radar-http
./start-cli.sh feature run radar/http.feature
```

`python3` ships with the macOS Command Line Tools; if it is missing, run `brew install python`.

Run the full self-check — it switches grounds per feature and exercises SQL, GraphQL, HTTP, Kafka and
Chromium:

```bash
./start-cli.sh plan start radar/radar-full-testing.yaml
./start-cli.sh plan status <run-id>
```

### 6. Stop or reset

```bash
cd docker
docker compose down
```

PostgreSQL data lives in `docker/dbdata` (gitignored), so it survives restarts. For a completely clean
slate — **this deletes all radar data** — run `rm -rf dbdata` while the stack is down.

## Define → launch → test

An ecosystem is just JSON. This one renders a single REST service:

```json
{
  "name": "example",
  "http-rest-servers": [
    {
      "name": "example-rest",
      "type": "http-rest-server",
      "calls": ["http/hello.json"]
    }
  ]
}
```

A feature describes what to check:

```text
Feature: Example REST service

  Aliases:
    rest: 'http://example-rest'

  Scenario: REST service answers hello world
    Given Send HTTP GET request to '$rest/hello'
    Then HTTP response status equals '200'
    Then Response body has field 'message' equal to 'hello world'
```

`./start-cli.sh project init` scaffolds this example project, including ecosystems, features, plans and
resources.

## Services and ports

| Service                 | Port          | Purpose                                        |
| ----------------------- | ------------- | ---------------------------------------------- |
| `radar_frontend`        | `8092`        | Web UI (nginx; proxies everything below)       |
| `radar_core_facade`     | `8090`        | Main REST API, `/graphql`, `/graphiql`         |
| `radar_ecosystem`       | `8093`        | Renders ecosystems into grounds                |
| `radar_tests`           | `8094`        | Feature and plan runner                        |
| `radar_docker_console`  | `8095`        | Ground lifecycle, status and container logs    |
| `radar_mcp_server`      | `8097`        | MCP endpoint for external agents               |
| `radar_db`              | `5434`        | PostgreSQL 17                                  |
| `radar_agent_server`    | `8096` (internal) | AI agent server, reached through `/agent-api/` |

## How it works

```text
browser ──> radar_frontend (nginx, :8092)
              ├─ /api/          ──> core-facade (:8090) ──> PostgreSQL (:5434)
              ├─ /launcher-api/ ──> ecosystem (:8093)  ──> docker/ground/<eco>
              ├─ /docker-api/   ──> docker-console (:8095) ──> host Docker daemon
              ├─ /tests-api/    ──> radar_tests (:8094)
              └─ /agent-api/    ──> agent server (:8096)  ·  MCP (:8097)
```

`ecosystem` only renders definitions — it never talks to Docker. `docker-compose-console` is the only
service with Docker access: it creates, starts, stops and inspects grounds. That separation keeps ground
lifecycle predictable and testable.

## CLI

```bash
./start-cli.sh ecosystem ls          # list ecosystems and ground state
./start-cli.sh ecosystem start radar-http
./start-cli.sh ecosystem status radar-http
./start-cli.sh ecosystem stop radar-http

./start-cli.sh project ls            # list projects
./start-cli.sh project init          # scaffold the example project
./start-cli.sh project attach ~/projects/my-app

./start-cli.sh feature ls
./start-cli.sh feature run radar/http.feature

./start-cli.sh step ls
./start-cli.sh plan ls
./start-cli.sh plan start radar/radar-full-testing.yaml
./start-cli.sh plan status <run-id>
./start-cli.sh config                # show endpoints and folders
```

Run `./start-cli.sh --help` or `./start-cli.sh <group> --help` for details. Every command is also
available as `python3 cli/radar.py <group> <command>`; see [cli/README.md](cli/README.md).

## Development

radar needs Java 21 only if you build the services outside Docker; the quick start does not.

```bash
# compile Java services with the Gradle wrapper
./gradlew :core-facade:compileJava
./gradlew :ecosystem:compileJava
./gradlew :radar:compileJava
./gradlew :docker-compose-console:compileJava
```

- **Frontend** is plain HTML/CSS/JS mounted into nginx — no build step, just refresh.
- **Rebuild after Java changes:** `cd docker && docker compose build <service> && docker compose up -d <service>`.
- **AI service** targets Python 3.12 and is built as a Docker image.
- **Tests:** there are no JUnit suites — the self-testing features and plans are the test suite.
  Run `radar/radar-full-testing.yaml` before sending a pull request.

Architecture notes and conventions live in the `AGENTS.md` file of every project directory, starting with
[AGENTS.md](AGENTS.md).

## Repository layout

| Path                      | What it is                                                          |
| ------------------------- | ------------------------------------------------------------------- |
| `core-facade/`            | Main REST API; owns the Postgres schema and Flyway migrations       |
| `ecosystem/`              | Renders ecosystems and unit templates into `docker/ground/<eco>`    |
| `docker-compose-console/` | Ground lifecycle, status and container logs                         |
| `radar/`                  | Feature and plan runner (scenario language, steps, assertions)                |
| `frontend/`               | Static control-room UI served by nginx                              |
| `cli/`                    | Dependency-free Python CLI                                          |
| `ai/`                     | Agent server, ecosystem factory and MCP server                      |
| `docker/`                 | Compose stack, nginx config, generated grounds and database data    |
| `projects/radar-project/` | Built-in project with example ecosystems, features and plans        |
| `test/`                   | Curl smoke scripts                                                  |

## Troubleshooting on macOS

- **`Cannot connect to the Docker daemon`** — Docker Desktop is not running. Start it and wait for the
  whale icon to report *running*.
- **`docker compose` not found** — update Docker Desktop; radar requires Compose v2.
- **Port already in use** — check the port, e.g. `lsof -nP -iTCP:8092 -sTCP:LISTEN`, then stop the other
  service or change the mapping in `docker/docker-compose.yml`.
- **First build is slow** — base images and Gradle/Maven dependencies are downloaded once and cached.
- **UI shows stale routes after recreating containers** — recreate the proxy:
  `docker compose up -d --force-recreate radar_frontend`.
- **AI console does not answer** — open **Settings → Tokens**, add your provider URL and API key, then
  check `docker compose logs -f radar_agent_server`.
- **Something is broken** — `docker compose ps` and `docker compose logs -f <service>` usually say why.

## Contributing

Bug reports and pull requests are welcome. Please read the relevant `AGENTS.md` first, keep feature files
in English, and run the full plan before submitting a change.

## License

Released under the [Apache License 2.0](LICENSE). © 2026 Rikard Berg
&lt;rikardbergemail@gmail.com&gt;.
