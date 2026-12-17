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
projects/00000000-0000-0000-0000-000000000001/
├── ecosystems/
│   ├── definitions/
│   │   ├── radar-database.json
│   │   ├── radar-graphql.json
│   │   ├── radar-http.json
│   │   └── radar-selftesting.json  # combined ground
│   └── resources/                 # shared by all definitions
│       ├── graphql/
│       ├── http/
│       └── redis/
└── tests/
    ├── features/
    │   ├── database.rfl
    │   ├── graphq.rfl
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
            ├── graphql/
            │   ├── get-user/{query.graphql,variables.json}
            │   ├── create-user/{query.graphql,variables.json}
            │   └── hello/{query.graphql,variables.json}
            └── http/
                ├── get-user/parameters.json
                ├── create-user/body.json
                ├── update-user/body.json
                └── delete-user/parameters.json
```

## Ecosystem JSON

An ecosystem is a dynamic JSON document. Array section names become unit tags.
Every unit needs a `type` and a mandatory `version`; supported types include:

```text
docker-service        1.0.0
postgresql-database   17
kafka                 3.9.0
redis                 7
router                1.30.1
http-rest-server      1.0.0
graphql-server        1.0.0
chromium-browser      1.0.0
```

`radar-database` contains only the database; `radar-graphql` contains the mock
GraphQL server and router; `radar-http` contains only the mock HTTP server.
`radar-chromium` contains a raw-HTML HTTP page server and a headless Chromium
browser unit for browser-rendering checks.
`radar-redis` contains two prefilled redis units (one from `.txt`, one from
`.json`) and is the self-testing ground for the redis steps.
`radar-selftesting` is the combined all-in-one ground.
```

## Feature tests

- English only (Radar Feature Language (RFL)); keep physical step lines ≤120 characters and split long
  steps across deeper-indented continuation lines.
- Every step used must be imported after the license header, before `Feature:`, with a
  mandatory version (for example `import radar.core.http.get@1.0.0`); only one
  version of a step package may be imported per feature.
- Add an `Aliases:` block after the `Feature:` description for repeated long
  resource paths and use `$alias` in steps; aliases are expanded before parsing.
- Features under `tests/features/**`.
- `Before every feature:` (or `Background:`) steps run before each scenario.
- Scenario-specific resources live in their own folder under
  `tests/resources/radar/db/`.
- Database connection YAML paths are relative to `tests/resources`.
- Step definitions live in `radar/src/main/resources/scansteps`.
- The self-testing feature inserts a row and reads it back:

```text
tests/features/database.rfl
```

## Ground generation

Ecosystem definitions are read by `radar_ecosystem`; generated files go to
`docker/ground/<ecosystem>` and are disposable. Do not edit generated ground
files here.

## Gotchas

- The Postgres facility creates `self_testing` on first database initialization.
- Feature plans switch between `radar-database`, `radar-graphql`, `radar-http`,
  `radar-kafka` and `radar-chromium`.
- GraphQL query fixtures contain `query`, `variables` and `response` in one JSON file.
- HTTP call fixtures contain request matching and response in one JSON file.
- Plan files live under `tests/plans/prod/*.yaml` or `tests/plans/dev/*.yaml`; each plan has a name,
  description, and feature/ecosystem pairs.
- Use the dedicated ecosystem for each feature when running a plan.

## Kafka and JSON/XML assertions

`tests/features/kafka.rfl` uses the `radar-kafka` ground and the
`radar/kafka/message.json` resource. JSON and XML assertion steps live in the
`json` and `xml` scan-step groups; `assertions.rfl` exercises both with
fixture resources, and the GraphQL feature uses the general JSON assertions over
its response body.
