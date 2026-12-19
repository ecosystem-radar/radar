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

# radar-central — AGENTS.md

Main REST API and database owner of the radar stack.

## Stack and role

- Spring Boot 3.5, Java 21, Spring MVC, JPA, Flyway.
- Owns the only Flyway migration set in the repository.
- Talks to Postgres; never talks to Docker.
- Stores chat sessions, transcripts, the per-user LLM provider settings and the per-user typed personalization settings.

## Endpoints

All are under `/api`:

```text
GET    /api/chat/session            latest stored session + transcript for the cookie user
POST   /api/chat/session?sessionId=&ecosystem= register a session and its ecosystem
POST   /api/chat/message            append {sessionId, role, text} to the transcript
DELETE /api/chat/session            forget it (New chat)
GET    /api/openapi-token           the user's provider URL + token (204 when unset)
PUT    /api/openapi-token           save {providerType, baseUrl, model, temperature, token}
DELETE /api/openapi-token           remove the stored credential
GET    /api/user-settings           load the cookie user's typed settings
PUT    /api/user-settings           replace {foldingSettings: {...}, selectedFiles: {...}} for the cookie user
PATCH  /api/user-settings/layout    update {branchPinned, sidebarWidth, planPanelHeight, planPanelOpen} for the cookie user
```

The AI console is ecosystem-only: `radar_agent_server` runs the workflow and
streams it over SSE. radar-central only stores the session and transcript. The
console registers a session through `POST /api/chat/session`, appends each
agent comment through `POST /api/chat/message`, restores both on load and
deletes them on New chat. The `ecosystem` column keeps the ecosystem the
session is working on.

The agent server checkpoints the workflow per chat session id. `New chat` and a
session replacement also delete that LangGraph thread (`checkpoints`,
`checkpoint_blobs`, `checkpoint_writes`) through `ChatCheckpointCleanup`, guarded
by `to_regclass('public.checkpoints')` because the agent server creates those
tables at runtime.

The caller's own `openapi_tokens` row holds the provider settings
(`providerType`, `baseUrl`, `model`, `temperature`, `token`) that the console
sends to the agent server. The row is one-to-one with the user and is deleted
with the user (`ON DELETE CASCADE`); nothing about the LLM provider is read
from properties.

`UserSettings` is the single per-user personalization object, also one-to-one
with the user (`user_settings.user_id`, `ON DELETE CASCADE`). Each concern is
a typed field on the model and a typed DTO field; do not expose an arbitrary
JSON bag. The current `foldingSettings` field is stored in the
`folding_settings` JSONB column and is modelled by `FoldingSettings` and
`FoldingProjectTreeSettings`; its shape is
`projectTree.<projectId>.<branchId>.expanded`. The `selectedFiles` field is
stored in `selected_files` JSONB and is modelled by `SelectedFileSettings`; its
shape is `projectFiles.<projectId>.<branchId>`. See
`documentation/standard/user_settings.md` for the extension and cleanup rules.
Deleting a project or branch removes those entries for every user through
`UserSettingsService`; do not leave orphaned entries behind.

CRUD slices:

```text
/api/organizations              name, description
/api/users                      name, email
/api/projects                   name, description
/api/project-integrations       name, type, integrationParameters, projectId
```

Auth and projects:

```text
GET  /api/auth/status
POST /api/auth/register
POST /api/auth/login
POST /api/auth/logout
POST /api/projects/attachRemoteGitProject
```

Auth uses an HttpOnly `radar_user` cookie (one year). Registration creates the
first organization and owner together. Projects are imported from Git into the
`radar_projects` Docker volume and count ecosystems, plans and features from the
working copy. `radar-project` is seeded from the central image and is built in.

Each slice has model, entity, dto, mapper, repository, service and controller.
Users belong to an organization many-to-one. Each project belongs to exactly one
organization one-to-one. Project integrations have a mandatory unique project
link; deleting a project cascade-deletes its integration. CRUD requests are `CreateRequest`/`UpdateRequest`
models. Services map request → model → entity for creates and update the loaded
entity from the incoming model for updates. Controllers only map models to DTOs;
services do not depend on DTOs.


## Database


- IDs are Java `String` and Postgres `VARCHAR(36)`. Never use UUID-typed columns or `java.util.UUID` fields/parameters; generate a string ID with `UUID.randomUUID().toString()` when needed.

- Postgres defaults: `localhost:5434/radar`, user/password `radar`.
- Migrations: `src/main/resources/db/migration/`; current schema is V25.
- Never edit an applied migration; add `V14__...sql` onward.
- Hibernate uses `ddl-auto=validate`; only Flyway changes the schema.
- Tables include `organizations`, `users`, `projects`, `project_integrations`,
  `chat_sessions`, `chat_messages`, `openapi_tokens` and `user_settings`.

## Config

`src/main/resources/application.yml`:

```text
SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME, SPRING_DATASOURCE_PASSWORD
```

Compose service: `radar_central`, host `8090`.

## Build

```bash
# from repository root
./gradlew :radar-central:bootJar

# or module context
docker build -t radar_central:local radar-central
```

## Key files

```text
src/main/java/com/ecosystem/radar/chat/controller/ChatController.java
src/main/java/com/ecosystem/radar/openapitoken/OpenApiTokenController.java
src/main/resources/application.yml
src/main/resources/db/migration/*.sql
```

## Gotchas

- `ddl-auto=validate` will fail startup if an entity and Flyway schema diverge.
- No unit test suite is checked in.

## Java conventions (mandatory)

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
  `subscribeOn`, `Schedulers`, or WebFlux endpoints. Use blocking Spring MVC.
