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

## CLI

The same APIs are available from a dependency-free Python CLI:

```bash
./start-cli.sh ecosystem ls
./start-cli.sh ecosystem start radar-http
./start-cli.sh feature run radar/http.feature
```

Run `./start-cli.sh --help` for the full command list.

## License

Released under the [Apache License 2.0](LICENSE). © 2026 Rikard Berg
&lt;rikardbergemail@gmail.com&gt;.
