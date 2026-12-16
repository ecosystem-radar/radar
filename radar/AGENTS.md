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

# radar — AGENTS.md

Feature/step runner and the radar self-testing API.

## Runtime

- Spring Boot 3.5 Spring MVC (`radar_tests`, host 8094).
- Reads features, plans and resources from `projects/<project>/<branchId>/tests`; every file API receives `branchId` in addition to the entity ID.
- Reads generated ground files from `/ground` (`docker/ground`).
- Does not own Docker; the local runner (called by execution-orchestrator) starts/stops grounds and links the
  runner to the ground network.
- No database/Redis of its own.

## Endpoints

```text
GET  /api/feature/features?branchId=...
GET  /api/feature/catalog?branchId=...
GET  /api/feature/resources
GET  /api/resources?projectId=&branchId=...   resource map (path, size, kind, editable)
GET  /api/resources/file?projectId=&path=&branchId=... one resource; content only when editable
PUT  /api/resources/file                     save a resource (text, existing file only)
GET  /api/feature/source?featureId=/00000000-0000-0000-0000-000000000001/tests/features/radar/database.rfl&branchId=...
POST /api/feature/source
PUT  /api/feature/source
DELETE /api/feature/source?featureId=/00000000-0000-0000-0000-000000000001/tests/features/radar/database.rfl&branchId=...
POST /api/feature/run?featureId=/00000000-0000-0000-0000-000000000001/tests/features/radar/database.rfl&branchId=...
GET  /api/scansteps/steps
GET  /api/scansteps/steps/{name}/source
```

`catalog` and feature results are DTOs (model -> MapStruct mapper -> DTO).
`/source` reads and writes a feature file; the tests mount must remain writable
for editor saves. `/api/resources` powers the resource panel in the feature, plan
and ecosystem editors: it lists `projects/<project>/tests/resources`, refuses
paths outside that root, and marks images, audio, other binaries and files above
1 MB as not editable (`editable=false`, no content).

## Feature parsing

English keywords only — Radar Feature Language (RFL), close to human language:

```text
Feature / Scenario / Given / When / Then / And / But
```

Long steps can be continued on deeper-indented lines; continuation lines are
joined to the previous step with a space. This is used for long resource paths.
Keep physical scenario/step lines at 120 characters or less. Split long steps at
natural clause boundaries; continuation lines must be deeper-indented than the
step and are joined with one space. Prefer short, readable instructions with
quoted connection paths/resources/values over long one-line paths.

Feature files live in:

```text
projects/00000000-0000-0000-0000-000000000001/<branchId>/tests/features/<area>/*.rfl
```
Place an `Aliases:` block after the `Feature:` line and description:

```text
Aliases:
  db: 'services/radar-database/db/radar-database-db-connection.yaml'
  insert-row: 'services/radar-selftesting/db/insert_and_read/self_testing.json'

Scenario: Example
  Given Insert into sql database '$db' ...
```

Aliases are substituted textually in the whole feature before parsing, so long
repeated resource paths should use `$alias` names. Alias names may contain
hyphens; values may be single- or double-quoted.

A `Before every feature:` block (or standard `Background:`) runs its steps before
each scenario. The self-testing feature uses it to clean all database tables.

## Feature plans

Feature plans live under `projects/00000000-0000-0000-0000-000000000001/tests/plans/<area>/*.yaml` and run features
sequentially. Example:

```yaml
name: radar-all-functionalities-testing
displayName: Radar all available functionality test plan
description: End-to-end radar self-check across SQL, GraphQL and HTTP grounds.
features:
  - feature: /tests/features/radar/database.rfl
    ecosystem: /ecosystems/radar-database/radar-database.json
  - feature: /tests/features/radar/graphq.rfl
    ecosystem: /ecosystems/radar-graphql/radar-graphql.json
```

Endpoints:

```text
GET  /api/feature/plan/plans
GET  /api/feature/plan/source?planId=/00000000-0000-0000-0000-000000000001/tests/plans/radar/radar-full-testing.yaml
POST /api/feature/plan/source
PUT  /api/feature/plan/source
DELETE /api/feature/plan/source?planId=/00000000-0000-0000-0000-000000000001/tests/plans/radar/radar-full-testing.yaml
POST /api/feature/plan/run?planId=/00000000-0000-0000-0000-000000000001/tests/plans/radar/radar-full-testing.yaml
POST /api/feature/plan/start?planId=/00000000-0000-0000-0000-000000000001/tests/plans/radar/radar-full-testing.yaml
GET  /api/feature/plan/runs/{id}
```

`/start` launches asynchronously and returns a run id; `/runs/{id}` reports the
current feature and completed feature results for live UI progress. `/run` keeps
the synchronous full-result behavior.

For each plan item, radar prepares its ecosystem ground through
`ECOSYSTEM_URL` + `ORCHESTRATOR_URL`, waits for `UP`, runs the feature, then
continues with the next item. The result reuses `FeatureResultDto` for each
feature and reports per-item status, duration, nested feature result and error,
plus the overall plan status.

## Language specification

The published definitions are:

- `documentation/standard/radar_language.md` — Radar Feature Language (RFL);
- `documentation/standard/radar_plan.md` — the plan format.

## Step architecture

Each step version is a package under:

```text
radar-core-steps/src/main/java/com/ecosystems/radar/scansteps/scanstep/<family>/<step>/version_<x>/
  model/       # StepDefinition + executable service references
  repository/  # loads definition.yaml
  service/     # implements ScanStep: getStepDefinition() and execute()
```

A step with another version is a separate step: its own classes, resources and
`package`/`version` in `definition.yaml`.

Families are `postgresql`, `graphql`, `kafka`, `http`, `chromium`, `redis`, `xml` and `body`.

Shared step helpers that talk to infrastructure — connections, clients, resource
readers — live under `src/libraries/<library>/version_<version>/java/com/ecosystems/radar/library/<family>/`
(for example `radar-core-steps/src/libraries/redis/version_5_2_0/java/com/ecosystems/radar/library/redis/RedisStepSupport`). Step packages contain only
`model`, `repository` and `service`; never put shared code inside a step.

PostgreSQL steps share the `scansteps/scanstep/postgresql/` package and are split by
step into `clean`, `insert`, `read`, `findlike`, `query`, `querycount`,
`queryequals` and `queryequalsordered`.

Definitions/resources are grouped by family and version:

```text
radar-core-steps/src/scansteps/http/get/version_1_0_0/resources/definition.yaml
radar-core-steps/src/scansteps/graphql/query/version_1_0_0/resources/definition.yaml
radar-core-steps/src/scansteps/kafka/produce/version_1_0_0/resources/definition.yaml
radar-core-steps/src/libraries/kafka/version_3_9_1/resources/facility.yaml
```

Each `definition.yaml` declares its import identity:

```yaml
package: "radar.core.http.get"
version: "1.0.0"
```

`ScanStep` contract:

```java
StepDefinition getStepDefinition();
void execute(ScanContext context);
```

`ScanStepRegistry` compiles templates into regexes and matches scenario text.
Steps have no ordering constraints; any defined step can follow any other step.
Step definitions are English-only.

## Feature imports

A feature imports every step it uses after the license header and before `Feature:`:

```text
import radar.core.http.get@1.0.0
import radar.core.http.status@1.0.0
```

- The version is mandatory; the package alone is not enough.
- Only one version of a step package may be imported per feature; a second
  import of the same package is an error.
- Every step used by a scenario or background must be imported, otherwise the
  feature fails before running with `step not imported: ...`.
- Old features stay valid because their imports pin the old step version.
- A package is an opaque identifier: the runner matches the `package` and
  `version` declared in `definition.yaml`, with no hardcoded prefix. radar's
  shipped steps use `radar.core.<family>.<step>`; a project may declare and
  import its own packages such as `example.component@1.0.0`.

Step names are prefixed with their family: `http-get`, `json-path-equals`, `kafka-produce`,
`sql-database-insert`, `chromium-open`, `xml-path-equals`, `body-load-from-resource`, `redis-set`.
New steps must follow the same pattern.

Chromium steps communicate directly with Chromium through CDP using Java
`HttpClient` and `java.net.http.WebSocket`; Selenium/WebDriver is not used.

Current step packages include:

```text
postgresql.clean, postgresql.insert, postgresql.read,
postgresql.findlike, postgresql.query, postgresql.querycount,
postgresql.queryequals, postgresql.queryequalsordered,
graphql.mutation, graphql.query, graphql.querypoll,
graphql.responsenoerrors, graphql.fieldnotempty,
graphql.fieldequalsvalue, graphql.fieldequalsnumber,
graphql.fieldequalsrequestfield,
http.get, http.post, http.put, http.delete,
http.status, http.fieldequals, http.requestheader, http.responseheader,
kafka.produce,
chromium.open, chromium.containstext, chromium.title,
redis.set, redis.setfromfile, redis.getequals, redis.getequalsfromfile,
redis.delete, redis.exists, redis.missing, redis.waitforvalue,
redis.waitforkey, redis.increment
```

## Redis steps

The redis unit runs Redis 7 and can be prefilled at start from an ecosystem resource:

- `.txt` — redis-cli commands, one per line (`SET key value`).
- `.json` — an object of key/value pairs.

Connections and file reads live in `radar-core-steps/src/libraries/redis/version_5_2_0/java/com/ecosystems/radar/library/redis/RedisStepSupport`; steps use a connection YAML
under `tests/resources`:

```yaml
host: redis-txt
port: 6379
```

Redis steps:

- `redis-set` and `redis-set-from-file` — set a key from text or a file.
- `redis-get-equals` and `redis-get-equals-from-file` — assert a key against text or a file.
- `redis-delete`, `redis-exists`, `redis-missing`.
- `redis-wait-for-value` and `redis-wait-for-key` — poll until a value/key appears.
- `redis-increment` — increment an integer key.

## Database steps

- `sql-database-insert` inserts JSON rows.
- `sql-database-clean` truncates all public tables in the selected database.
- `sql-database-read` finds any sql row matching a column value.
- `sql-database-find-like` finds an sql row using SQL LIKE.
- `sql-database-query` executes SQL from a file and stores the result rows.
- `sql-database-query-count` asserts the stored result row count.
- `sql-database-query-equals` compares stored rows with JSON in any order.
- `sql-database-query-equals-ordered` compares stored rows with JSON in order.

The `database` parameter is an explicit connection YAML path under
`projects/00000000-0000-0000-0000-000000000001/tests/resources`, for example:

```text
services/radar-database/db/radar-database-db-connection.yaml
```

Connection YAML:

```yaml
url: jdbc:postgresql://radar-database-db:5432/radar_database
username: radar
password: radar
```

There are no global DB/Kafka properties in radar `application.yml`.

## Self-testing ecosystem

`radar-selftesting` is a Postgres-only ecosystem:

```text
Features:
  projects/00000000-0000-0000-0000-000000000001/tests/features/radar/database.rfl
  projects/00000000-0000-0000-0000-000000000001/tests/features/radar/graphq.rfl
  projects/00000000-0000-0000-0000-000000000001/tests/features/radar/http.rfl

Database resources: projects/00000000-0000-0000-0000-000000000001/tests/resources/radar/db/
GraphQL resources:  projects/00000000-0000-0000-0000-000000000001/tests/resources/radar/graphql/
HTTP resources:     projects/00000000-0000-0000-0000-000000000001/tests/resources/radar/http/
Table:              self_testing (created by the Postgres facility init.sql)

Scenarios: SQL read/LIKE/count/equality, GraphQL query/mutation/poll, and HTTP
GET/POST/PUT/DELETE.
```

It has no router; database-only feature runs are allowed.

## Build

```bash
./gradlew :radar:compileJava
docker build -t radar_tests:local radar
```

Rebuild the image for Java/resource changes. Feature files and connection YAMLs
are mounted and do not require a rebuild.

## Gotchas

- No GraphQL router is required for database-only features.
- Feature catalog uses `FeatureParserService`; multiline continuation lines must
  be indented deeper than the step line.
- Step templates and features must stay English-only.
- If the runner is recreated while a ground is running, restart it and call
  `POST /api/grounds/<ground>/attachTests` (or restart the ground).
- No Gradle/JUnit test suite; verify with the self-testing feature.

## Kafka and JSON/XML assertions

Kafka steps cover topic create/delete/list, keyed produce, first/last/partition-offset
read, bounded polling, and key/value assertions. Generic assertion steps live in
the `json` and `xml` groups; GraphQL feature assertions use the general JSON
steps over the recorded response body.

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
