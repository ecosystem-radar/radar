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

# radar-project — AGENTS.md

Source data for ecosystems and radar feature tests.

## Layout

```text
projects/00000000-0000-0000-0000-000000000001/00000000-0000-0000-0000-000000000011/
├── AGENTS.md
└── radar/
    ├── ecosystems/
    │   ├── definitions/
    │   │   ├── radar-database.json
    │   │   ├── radar-http.json
    │   │   └── radar-selftesting.json  # combined ground
    │   └── resources/                 # shared by all definitions
    │       ├── http/
    │       └── redis/
    └── tests/
        ├── features/
        │   ├── database.rfl
        │   └── http.rfl
        ├── plans/
        │   ├── prod/
        │   │   ├── radar-minmal-regression.yaml
        │   │   └── radar-full-regression.yaml
        │   └── dev/
        └── resources/
            └── radar/
                ├── db/
                │   ├── radar-db-connection.yaml
                │   ├── insert_and_read/
                │   ├── find_like/
                │   ├── query_count/
                │   ├── query_any_order/
                │   └── query_ordered/
                └── http/
                    ├── get-user/parameters.json
                    ├── create-user/body.json
                    ├── update-user/body.json
                    └── delete-user/parameters.json
```

The `radar/` folder is the fixed hidden content root. Feature and resource references
inside plans/features remain project-relative (`/tests/...`, `/ecosystems/...`).

## Ecosystem JSON

An ecosystem is a dynamic JSON document. Array section names become unit tags.
Every unit needs a `type` and a mandatory `version`; supported units and their
current versions:

```text
chromium-browser      1.0.0X1.0
docker-service        1.0.0X1.0
grpc-server           1.0.0X1.0
http-rest-server      1.0.0X1.0
kafka                 3.9.0X1.0
mailpit               1.35.1X1.0
mongodb               7X1.0
mysql-database        8.4X1.0
postgresql-database   17X1.0
redis                 7X1.0
vault                 1.21.4X1.0
```

Versions use the `<product-version>X<adapter-version>` contract in
`documentation/standard/extension_versioning.md`.

Each product has its own self-test ecosystem and feature, and every feature is
included in `radar-full-regression.yaml`:

| Product | Ecosystem | Feature |
| --- | --- | --- |
| chromium-browser | `radar-chromium` | `chromium.rfl` |
| docker-service | `radar-docker-service` | `docker-service.rfl` |
| grpc-server | `radar-grpc` | `grpc.rfl` |
| http-rest-server | `radar-http` | `http.rfl` |
| kafka | `radar-kafka` | `kafka.rfl` |
| mailpit | `radar-mailpit` | `mailpit.rfl` |
| mongodb | `radar-mongodb` | `mongodb.rfl` |
| mysql-database | `radar-mysql` | `mysql.rfl` |
| postgresql-database | `radar-database` | `database.rfl` |
| redis | `radar-redis` | `redis.rfl` |
| vault | `radar-vault` | `vault.rfl` |
| python-executor runtime | `radar-database` | `runtime-python.rfl` |

`radar-database` contains only PostgreSQL; `radar-http` contains only the fixture HTTP server;
`radar-chromium` contains an HTTP page server and a headless Chromium browser unit.
`radar-redis` contains two prefilled Redis units (one from `.txt`, one from `.json`).
`radar-mailpit` contains the Mailpit SMTP/API unit; its feature sends a message through the
Python runtime and checks it through the Mailpit API.
`radar-docker-service` starts the Mailpit image through the generic `docker-service` unit and
checks the API over the ground network.
`radar-selftesting` is the combined all-in-one ground and does not replace per-product coverage.
``

## Feature tests

- English only (Radar Feature Language (RFL)); keep physical step lines ≤120 characters and split long
  steps across deeper-indented continuation lines.
- Every step used must be imported after the license header, before `Feature:`, with a
  mandatory version (for example `import radar.core.http.get@1.0.0X1.0`). A
  package + version pair may be imported once per feature; different target versions
  may coexist, as PostgreSQL `12X1.0` and `17X1.0` do in `database-mixed.rfl`.
- Add an `Aliases:` block after the `Feature:` description for repeated long
  resource paths and use `$alias` in steps; aliases are expanded before parsing.
- Features under `tests/features/**`.
- `Before every feature:` (or `Background:`) steps run before each scenario.
- Scenario-specific resources live in their own folder under
  `tests/resources/radar/db/`.
- Database connection YAML paths are relative to `tests/resources`.
- Step definitions live under `radar-core-steps/src/scansteps`.
- The self-testing feature inserts a row and reads it back:

```text
tests/features/database.rfl
```

## Ground generation

Ecosystem definitions are read by `radar-central`; the runner renders them into
the runner ground directory (default `~/.radar/runner/ground/<projectId>/<branchId>/radar/rendered_ground/`) and the generated ground is disposable. Do not edit
generated ground files here.

## Gotchas

- The Postgres facility creates `self_testing` on first database initialization.
- Feature plans switch between `radar-database`, `radar-http`,
  `radar-kafka` and `radar-chromium`.
- HTTP call fixtures contain request matching and response in one JSON file.
- Plan files live under `tests/plans/prod/*.yaml` or `tests/plans/dev/*.yaml`; each plan has a name,
  description, and feature/ecosystem pairs.
- Use the dedicated ecosystem for each feature when running a plan.

## Kafka and JSON/XML assertions

`tests/features/kafka.rfl` uses the `radar-kafka` ground and the
`radar/kafka/message.json` resource. JSON and XML assertion steps live in the
`json` and `xml` scan-step groups; `assertions.rfl` exercises both with
fixture resources, and general JSON/XML assertions verify their bodies.
