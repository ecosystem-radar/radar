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

[![Version: 0.0.1](https://img.shields.io/badge/version-0.0.1-blue.svg)](CHANGELOG.md)
[![License: Apache 2.0](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![Docker Compose](https://img.shields.io/badge/Docker-Compose%20v2-2496ED?logo=docker&logoColor=white)](https://docs.docker.com/compose/)

radar is a **local control room for service ecosystems**. Describe the services you need — a PostgreSQL
database, a REST API, a GraphQL endpoint, a Kafka broker, even a Chromium browser — in a small JSON file.
radar turns that definition into a reproducible Docker Compose stack on its own isolated network (a
*ground*) and gives you a web UI to launch, inspect and test it.

![Define a stack, launch it, test it](frontend/faq-images/define-launch-test.svg)

## Why radar

- **Reproducible by design.** The ecosystem JSON is the single source of truth; everyone gets the same
  stack.
- **Isolated grounds.** Every ecosystem runs on its own Docker network, so stacks never collide — and it is
  safe to break them.
- **Tests in plain English.** Features are written in radar scenario language — close to human language —
  and drive HTTP, GraphQL, SQL and Kafka checks against the ground you just launched.
- **One command.** Postgres, the services, the web UI and the optional AI assistant all start with
  `docker compose up`.

## Concepts

| Concept       | What it means                                                                         |
| ------------- | ------------------------------------------------------------------------------------- |
| **Ecosystem** | A JSON file listing the services (units) you want, plus their resources.              |
| **Unit**      | A reusable service blueprint: PostgreSQL, Kafka, GraphQL, REST, Chromium, router.     |
| **Ground**    | A running ecosystem: an isolated Docker network with generated containers and ports.  |
| **Feature**   | A `.feature` file in radar scenario language, with steps that call and assert against a ground. |
| **Plan**      | An ordered list of features and the ecosystems they need, run one after another.      |

## Quick start

**Docker is mandatory.** Install Docker before you start — radar runs entirely in Docker Compose.

```bash
git clone https://github.com/rikard-berg/ecosystem-radar.git
cd ecosystem-radar/docker
docker compose up -d --build
```

The first run downloads images and builds the Java and Python services, so give it a few minutes. When it
finishes, open **<http://localhost:8092>**, select `radar-selftesting` and press **Start ecosystem**.

To stop everything:

```bash
docker compose down
```

## Define → launch → test

An ecosystem is just JSON. It can mix mocked services with your own containers:

```json
{
  "name": "example",
  "http-rest-servers": [
    {
      "name": "example-rest",
      "type": "http-rest-server",
      "calls": ["http/hello.json"]
    }
  ],
  "docker-services": [
    {
      "name": "my-service",
      "type": "docker-service",
      "image": "ghcr.io/acme/my-service:1.2.3",
      "port": 8080,
      "mounts": [
        { "resource": "config/app.yaml", "target": "/app/config/app.yaml" }
      ]
    }
  ]
}
```

### Mocked services and resources

`http-rest-servers` starts a fixture-backed REST server. Each entry in `calls` is a resource path inside
the ecosystem's `resources/` folder: it matches a request — method and path, plus optional query and
headers — and returns a canned response, so no code is required:

```json
{
  "request": { "method": "GET", "path": "/hello" },
  "response": { "status": 200, "body": { "message": "hello world" } }
}
```

Edit `ecosystems/example/resources/http/hello.json` in the web UI and recreate the ground to apply the
change.

### Your own microservice image

`docker-services` runs real containers. Set `image` to any image Docker can pull, and use `mounts` to
inject files from the ecosystem's `resources/` folder into the container — above, `config/app.yaml`
becomes `/app/config/app.yaml`. `port` is optional and defaults to `8080`.

The container joins the ground's own Docker network, so other units and features reach it by name:
`http://my-service:8080`.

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

## CLI

The same APIs are available from a dependency-free Python CLI — and it is how you add your own project
to radar.

```bash
./start-cli.sh ecosystem ls
./start-cli.sh ecosystem start radar-http
./start-cli.sh feature run radar/http.feature
```

### Create a project

```bash
./start-cli.sh project init ~/code/my-stack
```

writes a ready-to-edit project (existing files are left untouched):

```text
ecosystems/example/example.json
ecosystems/example/resources/http/hello.json
tests/features/example/hello.feature
tests/plans/example/example.yaml
tests/resources/example/http/hello-parameters.json
README.md
```

A project is just a folder, so it can live anywhere: its own Git repository, or a folder inside the
application it tests. radar edits the files in place, so `git diff` and `git commit` pick up every
change you make in the UI.

### Attach it to radar

With the radar stack running, attach the folder:

```bash
./start-cli.sh project attach ~/code/my-stack
```

radar mounts the folder into the services, recreates them and registers the project. It then appears on
the **Projects** page of the web UI, and its ecosystems, features, plans and resources can be opened and
edited right there. Every edit is written straight into the folder on your machine.

The CLI identifies you by email; pass `--email` or set `RADAR_USER_EMAIL` to skip the prompt. Pass
`--name` to choose the project name (defaults to the folder name). List projects with
`./start-cli.sh project ls` and detach with:

```bash
./start-cli.sh project detach my-stack
```

Run `./start-cli.sh --help` for the full command list.

## License

Released under the [Apache License 2.0](LICENSE). © 2026 Rikard Berg
&lt;rikardbergemail@gmail.com&gt;.
