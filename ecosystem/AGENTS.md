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

# ecosystem — AGENTS.md

Ecosystem models and ground-rendering library. It is included by radar-central
and radar-runner; it does **not** start or stop Docker and exposes no HTTP API.

## Role

- Plain Java library; no HTTP service and no Spring Boot application class.
- Reads ecosystem JSON from `projects/<project>/<branch>/radar/ecosystems/definitions` recursively and returns `projectId`.
- Copies unit templates from `ecosystem-core-units/src/main/resources/ecosystems/units`.
- Writes generated files to the ground directory passed by the runner (`<ground root>/<projectId>/<branchId>/radar/rendered_ground`).
- No Docker socket, database or Redis.

## HTTP API

The ecosystem source/resource API lives in radar-central (`/api/ecosystems`).
The unit catalog/source API is served by radar-central backed by radar-hub.

```text
GET  /api/ecosystems
GET  /api/project-resources?resourceId=<ecosystems-resources-root>&branchId=...  resource map
GET  /api/project-resources/file?resourceId=<resource-id>&branchId=...           one shared resource
```

There is intentionally no start/stop/status/log endpoint here.

## Unit model

Each unit has a type, model, service, definition and Docker Compose renderer.
Current unit types:

```text
docker-service
ftp-server
s3-server
postgresql-database
redis
kafka
mongodb
mysql-database
grpc-server
http-rest-server
chromium-browser
mailpit
vault
```

Every unit is versioned. A unit is identified by `type` + `version`, and each
version has its own classes and its own resources — the same unit type with two
versions is two different units.

Shared render contracts live in `ecosystem`:

```text
src/main/java/com/ecosystems/units/unit/ground/
```

Unit implementations and resources live in `ecosystem-core-units`:

```text
src/main/java/com/ecosystems/units/unit/<unit>/version_<x>/
  model/
  service/
  ground/docker/
src/main/resources/ecosystems/units/<type>/version_<x>/
```

The `description.yaml` declares the `version` and its versioned `directory`:

```yaml
type: kafka
version: "3.9.0X1.0"
directory: kafka/version_3_9_0X1_0
```

Available versions (see `documentation/standard/extension_versioning.md`):

```text
kafka                 3.9.0X1.0
postgresql-database   17X1.0
redis                 7X1.0
mongodb               7X1.0
mysql-database        8.4X1.0
http-rest-server      1.0.0X1.0
chromium-browser      1.0.0X1.0
docker-service        1.0.0X1.0
ftp-server            1.0.54X1.0
s3-server             4.59X1.0
grpc-server           1.0.0X1.0
mailpit               1.35.1X1.0
vault                 1.21.4X1.0
```

Ecosystem JSON must declare `version` for every unit; a missing or unknown
version fails the ecosystem load.

`EcosystemUnitDefinition` exposes both `getDockerComposeRenderService()` and
`getUnitDockerComposeDefinitionService()`.

### Docker service unit

`docker-service` runs an arbitrary image as a ground service. Besides `image`,
`port` and `mounts`, it supports optional `environment` (KEY value object or
KEY=value array), `command`, `dependsOn` unit names (healthchecked units use
`service_healthy`) and a Docker `healthcheck` object. This lets a service wait
for Vault or another unit and receive its connection settings.

### Vault unit

`type: vault` runs HashiCorp Vault 1.21.4 in dev mode with an in-memory KV v2
mount at `secret/`, a configurable dev `rootToken` and a healthcheck. The
self-test ground `radar-vault` verifies the Vault steps, while
`radar-vault-service` starts a small Python service that reads and writes
Vault-backed settings.

### Redis unit

`redis` runs Redis 7 and can prefill the database at startup from an ecosystem
resource: a `.txt` file of redis-cli commands or a `.json` object of key/value
pairs. The template lives at
`ecosystem/src/main/resources/ecosystems/units/redis/`; the unit mounts the
resource at `/config/<file>` and the entrypoint loads it before reporting healthy.

### Chromium browser unit

`type: chromium-browser` starts a headless Chromium container with the Chrome
DevTools Protocol exposed through nginx on port 9222. The unit has its own
Dockerfile at `ecosystem/src/main/resources/ecosystems/units/chromium-browser/`
and accepts `name` and optional `port` (default 9222).

The browser is controlled by radar's own CDP client, not Selenium or WebDriver.
See `radar/AGENTS.md` for the Chromium steps.

### Ecosystem resource files

`POST /api/project-resources` writes a shared resource under
`projects/<project>/<branch>/radar/ecosystems/resources`. Body:

```json
{"resourceId": "/<projectId>/ecosystems/resources/http/greeting.json", "content": "{...}"}
```

Use it for HTTP REST call fixtures and other ecosystem resource files that
cannot be represented inside the ecosystem JSON.

### HTTP REST server unit

`type: http-rest-server` runs a fixture-backed HTTP server. A fixture response
body may be a JSON object or a raw string; use a `Content-Type` header for HTML
or other non-JSON pages. JSON fields:

```json
{
  "name": "my-http",
  "type": "http-rest-server",
  "calls": ["/ecosystems/resources/http/get-user.json", "/ecosystems/resources/http/create-user.json"]
}
```

- `calls` paths are project-relative paths under `/ecosystems/resources/`.
- Each call file contains a `request` matcher (`method`, `path`, optional
  `query`, optional `headers`, optional JSON `body`) and a `response` with
  `status`, optional `headers`, and optional JSON `body`.
- Call files are mounted read-only at `/config/calls`; only `server.py` is baked
  into the image.
- The server listens on container port `80`; no port is needed in its URL.
- The server exposes any method matching a fixture, plus `GET /health`.

### FTP server unit

`type: ftp-server` runs Pure-FTPd 1.0.54 from the official Alpine 3.25 base with
the pinned `pure-ftpd=1.0.54-r0` package. Pure-FTPd uses its ISC license and the
unit builds its own image without a third-party FTP wrapper. The entrypoint
supports optional anonymous access (enabled with `anonymous: true`) and one
optional PureDB account via `username` and `password`. All accounts share the
FTP root.

Seed files are configured as `files` entries with a resource under
`/ecosystems/resources/` and a path below the shared FTP root:

```json
{
  "name": "radar-ftp",
  "type": "ftp-server",
  "version": "1.0.54X1.0",
  "username": "radar",
  "password": "radar",
  "anonymous": true,
  "files": [
    {"resource": "/ecosystems/resources/ftp/seed.json", "path": "/public/seed.json"}
  ]
}
```

The server listens internally on port 2100. File operations are covered by the
`ftp-put-file`, `ftp-list-files`, `ftp-update-file` and `ftp-read-file` steps.

### S3 server unit

`type: s3-server` runs SeaweedFS 4.59 from the official
`chrislusf/seaweedfs:4.59` image (Apache-2.0). The unit config takes
`accessKey`, `secretKey`, optional `buckets` and optional `files`, where each
file maps a resource to a bucket and object key:

```json
{
  "name": "radar-s3",
  "type": "s3-server",
  "version": "4.59X1.0",
  "accessKey": "radar",
  "secretKey": "radar",
  "buckets": ["radar"],
  "files": [
    {
      "resource": "/ecosystems/resources/s3/seed.json",
      "bucket": "radar",
      "key": "/public/seed.json"
    }
  ]
}
```

The server listens internally on port 8333. The self-test feature uses AWS SDK
for Java v2 through the `s3` library and covers put, list, update, read and
waiting for an object.

## Ground rendering

`GroundService`:

1. Loads the ecosystem via `EcosystemService`.
2. Iterates units and asks each renderer for a compose part and files.
3. Writes `docker-compose.yml` with project name `<eco>-ground`.
4. Adds labels `radar.unit.type`, `radar.unit.name`,
   `radar.unit.healthchecked`.

Generated ground is disposable output; never edit it as source.

## Test ecosystem

`projects/00000000-0000-0000-0000-000000000001/00000000-0000-0000-0000-000000000011/radar/ecosystems/definitions/radar-selftesting.json` defines a PostgreSQL unit. Its
facility Dockerfile initializes the `self_testing` table.

## Build

```bash
./gradlew :ecosystem:compileJava
./gradlew :ecosystem:build
```

Root project dependency: radar-runner depends on this project.

## Gotchas

- Unit files are mounted at `/units`; changing them does not require an image
  rebuild for the running service.
- Ecosystem definitions and shared resources live under `projects/<project>/<branch>/radar/ecosystems`; changing them does not
  require an ecosystem rebuild.
- Start/stop/logs are handled by radar-runner for plan execution; there is no separate ground control service.
- No test suite.

## Source editor API

`GET /api/ecosystems/source?ecosystemId=...` reads the raw ecosystem JSON.
`PUT /api/ecosystems/source` validates JSON and writes it back.
`POST /api/ecosystems/source` creates a new ecosystem. Ecosystem IDs are full project-relative
`/ecosystems/definitions/<path>.json` paths. The ecosystems mount must remain writable for editor saves.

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
