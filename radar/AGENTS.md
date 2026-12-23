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

Core feature, plan and step library exposed by radar-central and executed by the feature executor.

## Runtime

- Java library with Spring components; no standalone HTTP service.
- Reads features, plans and resources from `projects/<project>/<branchId>/radar/tests`; the API layer passes `branchId` explicitly with every file ID.
- Does not own Docker; radar-central exposes the APIs and radar-runner executes features in disposable containers.
- No database/Redis of its own.

## Endpoints

```text
GET  /api/feature/catalog?branchId=...
GET  /api/project-resources?resourceId=<tests-resources-root>&branchId=... resource map (path, size, kind, editable)
GET  /api/project-resources/file?resourceId=<tests-resource-id>&branchId=... one resource; content only when editable
PUT  /api/project-resources/file             save a resource {resourceId, content} (text; creates a new file if needed)
GET  /api/feature/source?featureId=/00000000-0000-0000-0000-000000000001/tests/features/database.rfl&branchId=...
POST /api/feature/source
PUT  /api/feature/source
DELETE /api/feature/source?featureId=/00000000-0000-0000-0000-000000000001/tests/features/database.rfl&branchId=...
GET  /api/scansteps/steps
GET  /api/scansteps/steps/{name}/source
```

Feature and plan catalogs return the parsed models; feature execution results are mapped to DTOs.
`/source` reads and writes a feature file; the tests mount must remain writable
for editor saves. `/api/project-resources` powers the resource panels in the feature, plan and ecosystem
editors for both `tests/resources` and shared `ecosystems/resources`; it accepts only full resource IDs
under those roots and marks images, audio, other binaries and files above 1 MB as not editable
(`editable=false`, no content).

## Feature parsing

English keywords only — Radar Feature Language (RFL), close to human language:

```text
Feature / Scenario / Given / When / Then / And / But
On fail: / Verify (failure diagnostics)
```

An optional `On fail:` block at the end of a scenario runs its `Verify` steps only
after a normal step fails. All Verify steps run in the same ground and step
context, even when one Verify fails. The original failure stays primary, the
scenario remains FAILED, and diagnostic results are returned separately as
`onFailSteps`. Keep success-path assertions in the normal scenario; On fail adds
failure diagnostics and does not run when the scenario passes.

Long steps can be continued on deeper-indented lines; continuation lines are
joined to the previous step with a space. This is used for long resource paths.
Keep physical scenario/step lines at 120 characters or less. Split long steps at
natural clause boundaries; continuation lines must be deeper-indented than the
step and are joined with one space. Prefer short, readable instructions with
quoted connection paths/resources/values over long one-line paths.

Feature files live in:

```text
projects/00000000-0000-0000-0000-000000000001/00000000-0000-0000-0000-000000000011/radar/tests/features/<area>/*.rfl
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

Feature plans live under `projects/00000000-0000-0000-0000-000000000001/radar/tests/plans/prod/` or `tests/plans/dev/` and run features
sequentially. Example:

```yaml
name: radar-full-regression
displayName: Radar full regression
description: End-to-end radar self-check across database and HTTP grounds.
features:
  - feature: /tests/features/database.rfl
    ecosystem: /ecosystems/definitions/radar-database.json
  - feature: /tests/features/http.rfl
    ecosystem: /ecosystems/definitions/radar-http.json
```

Endpoints:

```text
GET  /api/feature/plan/plans
GET  /api/feature/plan/source?planId=/00000000-0000-0000-0000-000000000001/tests/plans/prod/radar-full-regression.yaml
POST /api/feature/plan/source
PUT  /api/feature/plan/source
DELETE /api/feature/plan/source?planId=/00000000-0000-0000-0000-000000000001/tests/plans/prod/radar-full-regression.yaml
POST /api/feature/plan/start?planId=/00000000-0000-0000-0000-000000000001/tests/plans/prod/radar-full-regression.yaml
POST /api/feature/plan/stop?id=...
GET  /api/feature/plan/history/{id}
```

`/start` creates the history row immediately and queues the run; the history row id
is the run id. The frontend polls `/history/{id}` (or `/history?projectId=&branchId=`)
and renders the persisted state. `/stop` requests cancellation through the same
single-thread queue. For each plan item, radar-central calls the runner to start the
branch-scoped ground, runs the feature, stops the ground, and then continues with the
next item.

## Language specification

The published definitions are:

- `documentation/standard/radar_language.md` — Radar Feature Language (RFL);
- `documentation/standard/radar_plan.md` — the plan format;
- `documentation/standard/extension_versioning.md` — extension versioning and the
  self-test coverage contract.

## Step architecture

Each step version is a package under:

```text
radar-core-steps/src/scansteps/<family>/<step>/version_<x>/java/com/ecosystems/radar/step/scanstep/<family>/<step>/version_<x>/
  model/       # StepDefinition + executable service references
  repository/  # loads definition.yaml
  service/     # implements ScanStep: getStepDefinition() and execute()
```

A step with another version is a separate step: its own classes, resources and
`package`/`version` in `definition.yaml`.

Families are `postgresql`, `mysql`, `kafka`, `http`, `grpc`, `chromium`, `mongodb`, `redis`,
`mail`, `ftp`, `s3`, `runtime`, `xml`, `json` and `body`.

Extension versions follow `documentation/standard/extension_versioning.md`: the version is
`<product-version>X<adapter-version>`, for example `1.35.1X1.0` or `17X1.0`. The version is
part of the package path and of step imports; the version in a feature import is mandatory.

Shared step helpers that talk to infrastructure — connections, clients, resource
readers — live under `src/libraries/<library>/version_<version>/java/com/ecosystems/radar/library/<family>/`
(for example `radar-core-steps/src/libraries/redis/version_7X1_0/java/com/ecosystems/radar/library/redis/RedisStepSupport`). Step packages contain only
`model`, `repository` and `service`; never put shared code inside a step.

PostgreSQL steps share the `step.scanstep.postgresql` package and are split by
step into `clean`, `insert`, `read`, `findlike`, `query`, `querycount`,
`queryequals` and `queryequalsordered`.

Definitions/resources are grouped by family and version:

```text
radar-core-steps/src/scansteps/http/get/version_1_0_0X1_0/resources/definition.yaml
radar-core-steps/src/scansteps/kafka/produce/version_3_9_0X1_0/resources/definition.yaml
radar-core-steps/src/libraries/kafka/version_3_9_0X1_0/resources/definition.yaml
```

Each `definition.yaml` declares its import identity:

```yaml
package: "radar.core.http.get"
version: "1.0.0X1.0"
```

`ScanStep` contract:

```java
StepDefinition getStepDefinition();
StepExecutionResultData execute(ScanContext context);
```

`ScanStepRegistry` compiles templates into regexes and matches scenario text.
Steps have no ordering constraints; any defined step can follow any other step.
Step definitions are English-only.

`StepExecutorService` returns `StepExecutionResultData` with `success`,
human-readable `errorMessage` lines, and `attachments`. Logical assertion
failures must be returned with `StepExecutionResultData.failure(...)`; do not
throw for an expected/actual mismatch. Each step family builds its own
attachments in its library from the evidence that family owns (for example HTTP
response body/headers/cookie, JSON/XML body, Kafka message body/metadata, SQL
query metadata, Redis key/value state) rather than assuming another step's
state. Do not add error-only values to `ScanContext.headers()`: headers are step
outputs for subsequent steps. Failure evidence belongs in attachments, as text,
JSON (`type: "json"`), or base64-encoded binary (`Attachment.of`). Uncaught
exceptions are system failures, recorded as `stepCrashException` and displayed
separately. Attachments are rendered in the runner's Attachments tab (text and
images).

## Feature imports

A feature imports every step it uses after the license header and before `Feature:`:

```text
import radar.core.http.get@1.0.0X1.0
import radar.core.http.status@1.0.0X1.0
```

- The version is mandatory; the package alone is not enough.
- A package + version pair may be imported once per feature; a second
  import of the same pair is an error. Different target versions of the same package
  may coexist in one feature (for example PostgreSQL `12X1.0` and `17X1.0`).
- Every step used by a scenario or background must be imported, otherwise the
  feature fails before running with `step not imported: ...`.
- Old features stay valid because their imports pin the old step version.
- A package is an opaque identifier: the runner matches the `package` and
  `version` declared in `definition.yaml`, with no hardcoded prefix. radar's
  shipped steps use `radar.core.<family>.<step>`; a project may declare and
  import its own packages such as `example.component@1.0.0X1.0`.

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
http.get, http.post, http.put, http.delete,
http.status, http.fieldequals, http.requestheader, http.responseheader,
kafka.produce,
chromium.open, chromium.containstext, chromium.title,
redis.set, redis.setfromfile, redis.getequals, redis.getequalsfromfile,
redis.delete, redis.exists, redis.missing, redis.waitforvalue,
redis.waitforkey, redis.increment,
ftp.list-files, ftp.put-file, ftp.update-file, ftp.read-file, ftp.wait-for-file,
s3.list-objects, s3.put-object, s3.update-object, s3.read-object, s3.wait-for-object
```

## Redis steps

The redis unit runs Redis 7 and can be prefilled at start from an ecosystem resource:

- `.txt` — redis-cli commands, one per line (`SET key value`).
- `.json` — an object of key/value pairs.

Connections and file reads live in `radar-core-steps/src/libraries/redis/version_7X1_0/java/com/ecosystems/radar/library/redis/RedisStepSupport`; steps use a connection YAML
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
`projects/00000000-0000-0000-0000-000000000001/radar/tests/resources`, for example:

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
  projects/00000000-0000-0000-0000-000000000001/radar/tests/features/database.rfl
  projects/00000000-0000-0000-0000-000000000001/radar/tests/features/http.rfl

Database resources: projects/00000000-0000-0000-0000-000000000001/radar/tests/resources/radar/db/
HTTP resources:     projects/00000000-0000-0000-0000-000000000001/radar/tests/resources/radar/http/
Table:              self_testing (created by the Postgres facility init.sql)

Scenarios: SQL read/LIKE/count/equality and HTTP GET/POST/PUT/DELETE.
```

Database-only feature runs are allowed.

## Build

```bash
./gradlew :radar:compileJava
```

Feature files and connection YAMLs are project data and do not require a rebuild.

## Gotchas

- Feature catalog uses `FeatureParserService`; multiline continuation lines must
  be indented deeper than the step line.
- Step templates and features must stay English-only.
- If the runner is recreated while a ground is running, restart it and rerun the plan.
- No Gradle/JUnit test suite; verify with the self-testing feature.

## Kafka and JSON/XML assertions

Kafka steps cover topic create/delete/list, keyed produce, first/last/partition-offset
read, bounded polling, and key/value assertions. Generic assertion steps live in
the `json` and `xml` groups.

## Java conventions (mandatory)

- Identifiers are strings everywhere: use `String` in models, DTOs, entities and APIs, and `VARCHAR(36)` in Postgres. `java.util.UUID` is allowed only to generate a string ID (`UUID.randomUUID().toString()`), never as a field/parameter/column type.
- Required method parameters, including controller path, query, header and body parameters, and required model fields use Lombok `@NonNull`; optional parameters and fields use Spring `@Nullable`. Do not write manual `if (x == null)` guards for these contract violations; annotate the parameter/field instead. Keep null checks only for optional lookups or validation of untyped nested input such as individual map/list elements; HTTP request DTOs keep Jakarta validation for 400 responses.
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
