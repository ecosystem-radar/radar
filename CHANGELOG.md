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

# Changelog

All notable changes to radar are documented in this file. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1.2] - 2026-12-14

### Added
- Projects are Git repositories with UUID branch worktrees under `<projectId>/<branchId>`; each branch has a `main` flag, and branch IDs are passed separately from file IDs. Main branches are read-only and change only by merge (local) or GitLab; a project can have several main branches, each a merge target. Local projects also have one optional working branch that is auto-deleted after merge, while GitLab branches are committed/pushed but never merged by radar. The UI now has a branch selector beside the run button, defaulting to a main branch, and branch deletion removes its worktrees and plan history. Runner work directories, temporary plan execution and Docker ground names include the branch id.

### Changed
- All file, plan, resource, ecosystem and runner APIs now require an explicit `branchId`; plan execution history stores it and the history dock follows the selected branch. Project branches are UUID folders and human branch names are UI labels only. The CLI now resolves project and branch context, accepts `--project`/`--branch` on feature, plan and ecosystem commands, and adds `radar branch ls/create/delete/merge`. Execution result models and DTOs now use explicit execution names: `FeatureExecutionResult`, `ScenarioExecutionResult`, `StepExecutionResult`, `PlanExecutionResult`, `PlanItemExecutionResult` and `ComposeExecutionResult`. Feature and plan catalogs now return the parsed `Feature` and `Plan` models with their IDs; the duplicate summary entities and DTOs were removed, and `/api/feature/features` was merged into the catalog endpoint. The plan model and DTOs were renamed from `FeaturePlan*` to `Plan*`; API routes remain under `/api/feature/plan`. The Java `scansteps` packages were renamed to `step`; `Scenario` moved to `com.ecosystems.radar.scenario` and `Step` moved to `com.ecosystems.radar.step.model`. Plan execution is now a single-threaded central orchestration queue. The execution history row id is the run id, history rows are created before runner commands, and the frontend polls history. Stop requests use the same queue; stale queued/running runs are failed on startup. Main-branch state now lives on the branch as `main`; projects have no singular main branch. Multiple immutable main branches are supported, each can be a merge target, and local projects allow multiple main branches plus one working branch. Ground rendering now uses the runner parent `EcosystemRepository` and `GroundService`; unit services are passed to `EcosystemRepository.fromSource` per ground, and `GroundRenderFactory`/`GroundRenderRequest` were removed.
- Ecosystem definitions now live under `ecosystems/definitions/` (with arbitrary subfolders) and all ecosystems share mandatory `ecosystems/resources/`. Ecosystem JSON references resources as project-relative paths beginning `/ecosystems/resources/`; resource IDs use the same shared root, the API addresses resources by project instead of by ecosystem, and the UI and runner use shared resources.
- Runner ground and feature requests no longer repeat `projectId`; it is resolved from the full `ecosystemId` or `featureId`.
- Test and ecosystem resources are now one `ProjectResource` feature served by `ProjectResourceService` and `/api/project-resources`; files are addressed by full `resourceId` plus `branchId`, lists use the folder resourceId, and the old `/api/resources` and `/api/ecosystems/resources` routes were removed.
- The built-in self-testing project now keeps its features directly under `tests/features/` and splits plans into `tests/plans/prod/` and `tests/plans/dev/`. Prod contains `radar-minmal-regression.yaml` (Kafka, MySQL, Chromium) and `radar-full-regression.yaml` (all features).
- radar-central no longer declares ground/ecosystem rendering settings or documents removed ground endpoints; ground lifecycle lives only in the runner.
- Remaining unused ground/ecosystem configuration fields were removed from the shared properties, service defaults and Compose environment. Architecture and step-source documentation now reflects the library/central/runner split.
- Branch selection is now passed explicitly through controllers, services and repositories. The request-thread branch context and the test-resource ThreadLocal context were removed; the feature executor uses its explicit branch and tests-directory configuration.
- Project rows now show a pointer cursor across the full row. The Settings and CI/CD links in the project tree stay expanded when a project is opened; collapse and expand actions affect only file folders.
- The managed `radar-project` no longer uses a public built-in flag: it is shown as a local project, uses a generic delete permission, and its description now reads “Local radar project”. The seed identity and protection remain internal.
- Added per-user project-tree fold state: `UserSettings` is stored one-to-one with the logged-in user, uses typed DTO/model fields with `foldingSettings` persisted as JSONB, restores expanded folders for each project and branch, and is cleaned for every user when a project or branch is deleted. The schema and extension rules are documented for future developers.
- Required user-settings inputs and model fields now use Lombok `@NonNull` contracts instead of manual null guards; the project-wide rule is documented in the Java conventions.
- Required request DTO fields and controller/service request parameters across the backend now use Lombok `@NonNull` contracts, with Jakarta validation at the HTTP boundary; manual null guards for required request fields were removed, and the runtime/editor-theme request records became typed classes.
- Identifiers are now strings throughout: Java models, DTOs, entities and API parameters use `String`, and Postgres ID columns use `VARCHAR(36)`, even when values are generated from UUIDs. Migration V21 converted all UUID columns and restored foreign-key constraints.
- Optional request fields and parameters now carry explicit Spring `@Nullable` annotations, and required private helper parameters are marked `@NonNull` (for example the user-settings cleanup helpers).

### Fixed
- Starting a temporary plan now removes all other temporary-plan execution histories, so the dock keeps at most one temporary plan record and stale temp-run updates cannot recreate old records.
- Plan execution history rows now use the history id as the run id. Starting a plan creates a queued row, replaces the prior row for that plan and branch, and rejects a simultaneous run of the same plan and branch with 409.
- Corrected the GHCR image paths in `docker-compose.release.yml`; the release stack now pulls the published images from `ghcr.io/ecosystem-radar/radar/*`.
- The project tree no longer duplicates `tests/features` and `tests/plans` when feature and plan models already carry full project-relative IDs.
- Project scaffolding now creates the shared `ecosystems/definitions` and `ecosystems/resources` layout and uses project-relative feature, ecosystem and step-resource references.
- GitLab projects are now always root-only: `radarPath` was removed from `radar-config.yaml`, CLI scaffolding, project settings and integration metadata; repository import validates the radar structure at the repository root.
- SnakeYAML parsers are no longer shared between concurrent requests; parallel plan-list requests no longer fail with a spurious `expected <document start>` error.

### Removed
- The `execution-orchestrator` service and its separate ground control path were removed; plans now use `radar-central -> radar-runner` directly. The ground control panel and the CLI ecosystem start/status/stop commands were removed until a new orchestrator is designed.
- Direct single-feature run state was removed; all feature execution now runs through a plan and its `PlanRunState`. The unused `FeatureRunState`, `FeatureStepState`, `FeatureRunRegistry` and their DTOs/endpoints were deleted.
- GraphQL support was removed for now: GraphQL libraries/steps, GraphQL server and router units, central Spring GraphQL, and GraphQL project assets, plans and documentation were deleted. It will be reintroduced separately.
- The old Control panel/ground dashboard has been removed with its dead styles, unused UI state field, runner ground-status endpoint and stale README screenshot, ahead of a clean redesign.

## [0.1.1] - 2026-12-14

### Fixed
- Republished the release after correcting the PyPI trusted-publisher setup; the CLI package is now published together with the installers and container images.

## [0.1.0] - 2026-12-14

### Added
- Plan history steps now link to their feature file in the editor; the history dock is global and stays open with the same statuses after the step navigation.
- Added `PlanExecutionHistory`, persisted one row per plan, storing the project, plan path, start/end time, duration, plan status and the complete feature/step execution state as JSON. Starting a plan replaces the old history, and the dock lists every plan in the project as a folded tree of features and steps; its header collapses the whole dock, shows the running plan name or `Running plans: N`, and the dock height is resizable. The dock starts folded on project pages, unfolds when a plan or feature is launched, and feature pages include the generated temporary plan.
- Added a reusable bottom plan-run status dock showing the plan, features and steps as a collapsible tree with green checks for passed items and red crosses for failed items; feature and plan failures are derived from their steps. The dock is used by the project page and every RunBar launcher.
- Dev mode now rebuilds the `radar-feature-executor:local` image, so feature execution still works after a full clean and the plan status dock shows live step results.
- Added `./scripts/radar-mode.sh clean` for a full local uninstall: Radar stacks, images, volumes, `~/radar`, `~/.radar`, the launch agent and generated data are removed, with an optional `--with-cli` to uninstall the CLI.
- Feature files select an ecosystem and run through an automatically maintained temporary plan, while project pages run an existing plan; the launcher uses compact feature/ecosystem fields and an icon-only play action.
- The file-editor project tree now starts collapsed and has collapse-all and expand-all controls next to the project name; file editors no longer repeat the file title and path above the run panel.
- The UI now blocks every page until the first account is registered or an existing user logs in. Registration/Login is a narrow gate with required-field validation and per-field errors.
- Added the macOS `scripts/radar-mode.sh` switch between the installed release and the local development stack.
- Added the radar brand mark and logo lockups, plus a favicon and social preview for the project.
- Added `radar runner autostart enable`, `disable` and `status` commands for managing the macOS launch agent.

### Changed
- DTOs no longer carry redundant `projectId` fields when the target ID already includes the project; plan execution history is queried by its canonical `plan_id` prefix.
- Canonical file-backed entity IDs now start with `/`: `/<projectId>/<project-relative path>`; project documents use `/<project-relative path>` for file references, without the project id.
- Project id and relative path extraction no longer performs a filesystem lookup; validation happens when the file path is actually resolved.
- File-backed entity IDs are now exact project-relative paths: feature IDs include `tests/features/`, plan IDs include `tests/plans/`, and ecosystem IDs include `ecosystems/<name>/<name>.json`; plan YAML references the same relative paths.
- Plan and feature repositories now resolve files directly from the project path plus the entity-relative path; the plan path helper object was removed.
- Project files are resolved by one filesystem project repository shared by central, the runner and the feature executor; the database is no longer consulted for project paths.
- Feature plan repositories no longer carry a separate workspace field; entity IDs are built from the project-scoped ID prefix supplied by the path resolver.
- Ecosystem listings now expose the full `ecosystemId`; repositories no longer model a separate workspace prefix internally.
- Ecosystem repository now derives the project from the ecosystem ID through the project repository, then resolves the entity file inside that project; the separate workspace lookup layer was removed.
- Required values fail fast instead of being silently defaulted; defensive null/blank guards were removed except where absence is real domain state.
- Project-scoped paths now require mandatory IDs and resolve strictly through the project repository; silent defaults, legacy draft lookup and filesystem project scanning were removed.
- Ground lifecycle commands and APIs now address ecosystems by full `ecosystemId`; resource listings expose a full `resourceId` alongside the relative path.
- Chat sessions now store ecosystem references as `ecosystemId`; the local database was recreated from the clean schema.
- Run profiles, plan history and their database columns now consistently use `featureId`, `planId` and `ecosystemId`; the dev database is recreated from scratch rather than migrated.
- Plan items and run states now use full `featureId`/`ecosystemId` values, and current feature/ecosystem state fields are named IDs.
- Feature and plan APIs/UI now use `featureId`/`planId` fields consistently, including summaries, run states and history.
- Ecosystem APIs now address an ecosystem by its full `ecosystemId` (`projectId/ecosystems/<name>/<name>.json`); projectId is no longer repeated in ecosystem service/resource methods and ecosystem DTO fields use IDs.
- Removed the name-based ecosystem `definition` endpoint and other legacy scans; project, plan and feature request parameters are now named `projectId`, `planId` and `featureId` across API, UI and CLI.
- Projects use a stable UUID string as their identity, their physical folder under `/projects` is the UUID, and the stored DB path is resolved before every file operation. Feature, plan, resource and history paths start with that id; dot-prefixed folders are hidden from the UI; project panels show the project name, not the UUID.
- Plan history rows now show the execution time per feature and per step, and steps use a pointer cursor because they open the feature editor.
- The plan history dock filters to the launched plan on the project page and to the feature temporary plan on feature editors; other plans are hidden in those contexts.
- The Dev tools launcher spans the full content width without side gaps and keeps its labels in both floating and pinned states; floating uses a right-side pin/unpin control, while pinning returns it to the normal in-page position and the bottom history dock stays independent.
- The main navigation width no longer changes between pages, stays user-resizable on all screens and persists across reloads. Editor pages no longer zoom the sidebar.
- Removed the duplicate resource title/path header; the file editor relies on the left project tree to show the current file.
- Reduced the resource editor monospace text size for easier scanning of large JSON files.
- The macOS mode switcher is now clean by default: switching stacks deletes the radar Docker volumes, while `--keep-data` preserves them.
- Reorganized documentation into `documentation/install`, `documentation/operations` and `documentation/images`, with a documentation index.
- Moved release/development switching and extension hub details into the operations documentation before the Roadmap.
- Updated the product branding to the pulse radar mark: dark rounded tile, cyan rings and a bright core without the amber contact.
- On macOS, `radar install runner` now installs and loads a `com.radar.runner` LaunchAgent so the local runner starts at login and is restarted if it exits.

### Removed
- Run profiles were removed; every feature or plan run starts a plan directly, with feature runs using a maintained temporary plan.
- Project drafts, draft workspaces and the draft UI/API were removed; files are edited directly in the project folder.

### Fixed
- Switching between files in the editor now reloads the selected feature, plan, ecosystem or resource instead of leaving the previous file on screen.
- The first user can now register on a fresh installation even though the built-in system organization already exists; registration is gated by the user count, not the organization count.

## [0.0.9] - 2026-12-13

### Added
- Replaced the classic static UI with the Vue 3 + Vite + TypeScript frontend in
  `frontend-vue`, served on port 8092. It reuses one shell, navigation, project
  tree and source editor across its routes and proxies the same backend APIs.
- Added an **Appearance** settings tab with a light or dark theme for the Radar
  control room. The choice is stored in the browser and is independent from the
  editor syntax theme.
- Published versioned application container images to GitHub Container Registry after a successful release, covering the services used by the main Docker Compose stack. Release and image workflow runs are named **Release runner <version>** and **Release images <version>** in GitHub Actions.
- Moved projects, extension catalogs and PostgreSQL data to named Docker volumes in both development and release Compose files; `radar-project` is seeded on first start and preserved across upgrades.
- Removed local-folder project import from the UI, API and CLI. Projects are imported from GitLab; local project scaffolding remains available for creating a repository to push and import. Central files are installed under `~/radar/central` and runner files under `~/radar/runner` by default.
- Added a release `docker-compose.release.yml` built on published GHCR images and attached to every GitHub Release, so central starts without downloading the source tree or building images locally.
- Added a standard Python package for the Radar CLI, published to PyPI and attached to GitHub Releases with the release version embedded. It installs on macOS, Windows and Linux with `pip` or `pipx`.
- Added self-contained macOS runner archives for Apple Silicon and Intel with a bundled Temurin 21 JRE, and switched `radar install runner` on macOS to download them instead of source code.
- Added `radar install` platform detection and installation shortcuts for the runner and central stack, including Debian/RPM package selection and self-contained macOS archive installation.
- Added short install paths in the README with separate full manual guides for Debian/Ubuntu and macOS, including CLI, runner and central installation, file locations and the release-version update step.
  The release workflow validates that the install guides reference the current release version.
- Added tag-driven GitHub Actions releases for the Debian and RPM runner installers, with versioned package names, SHA256 checksums and GitHub Release downloads.
- Added a MySQL 8.4 unit, MySQL database steps and a self-testing plan for
  insert, read, LIKE and query assertions.
- Added a gRPC server unit with the standard health service and a gRPC health
  step, plus a self-testing plan.
- Added global editor themes. A CodeMirror 6 editor highlights RFL, JSON, YAML,
  Python and plain text through TextMate scopes, while database-backed themes
  map scopes to colors and font styles. RFL keywords, including `import`, use
  a purple accent and package versions are blue. JSON uses purple keys, green
  strings and blue numbers; YAML follows the same resource-editor palette.
  Forty languages are registered, including SQL, Python, JavaScript,
  TypeScript, Java, Go, Rust, the XML family, HTML, CSS, GraphQL, CSV,
  Dockerfile, JSON5/JSONC/JSON Lines, Protobuf, Avro and Thrift.
  **Settings → Editor themes** lets you create, edit, preview and activate a
  theme for every editor file type.
- Features can declare `runtime: <name>@<version>` after imports. The runner
  resolves the name in the built-in/custom runtime catalog, starts the image in
  the active ground network, waits for its healthcheck, and passes
  `RADAR_RUNTIME_URL` to the feature executor. Added `radar-core-runtimes` with
  a `bare-python-runtime` 3.12.16 executor, a REST step that sends a
  `tests/resources` directory as zip, a runtime test plan that validates the
  returned JSON body with the JSON step, and a **Runtimes** tab for custom
  database-backed runtimes.
- `start-runner.sh` accepts `--runner-id`, `--central-url`, `--hub-url`,
  `--runner-name`, `--runner-type`, `--cache` and `--port`, saves them to
  `~/.radar/runner/config.yaml`, and starts the runner. The project CI/CD page
  shows a copyable start command, including runner name and type, under every runner.
- Unit, step, library and feature catalogs now include a SHA-256 `hash` of the
  artifact/source. The runner compares the local cache hash with the hub catalog
  and re-downloads a jar when its content changed even if the version did not.
- PostgreSQL steps and libraries are versioned with PostgreSQL itself: steps
  live under `src/scansteps/postgresql/<step>/version_<17|12>`, the matching
  `postgresql` libraries contain driver 42.7.7 for 17 and 42.2.20 for 12, and
  the PostgreSQL driver is loaded per step. Added PostgreSQL 17, PostgreSQL 12
  and mixed-driver read features plus `radar-postgresql-testing`.
- Steps now live under `radar-core-steps/src/scansteps/<group>/<step>/version_<version>`
  with separate `java` and `resources` folders. Gradle discovers every step and
  version, compiles each step against the libraries declared in its
  `definition.yaml`, and packages only step classes/resources. The runner caches
  library jars, and the feature executor loads every step together with its
  libraries in an isolated classloader.
- Facility libraries now live under `radar-core-steps/src/libraries/<name>/version_<version>`
  with their sources and `definition.yaml` resources together. Gradle discovers
  every version, creates a source set, reads Maven dependencies from the
  definition, and publishes a dependency-complete library jar to
  `radar-hub/extensions/libraries`. Step definitions declare the library
  version they use.
- radar-hub now publishes versioned facility libraries under
  `extensions/libraries`: each library has a `definition.yaml` with its Maven
  dependencies, a README, and a jar containing the library classes plus its
  dependencies (without Spring). `radar-core-steps` compiles each library in
  its own Gradle source set and includes the library classes in step jars.
- radar-runner now owns reusable ground sessions: `POST /internal/runner/grounds/start`
  always stops older grounds, `POST /internal/runner/features/run` executes a
  feature on the active ground, and `POST /internal/runner/grounds/stop` tears
  it down. A disposable `radar-feature-executor` container joins the ground
  network, writes `result.json`, and the runner returns the feature result.
  radar-central plan execution now calls these runner endpoints and keeps the
  plan sequence/status.
- Radar-central now serves the ecosystem source/resource API and the
  hub-backed unit catalog; the ecosystem module is included as a library
  dependency, not a separate HTTP service. The runner downloads ecosystem
  sources/resources from radar-central, and the frontend `/launcher-api` proxy
  points there.
- radar-hub exposes a unit-source endpoint that extracts `description.yaml`
  directly from the indexed unit jar. The hub no longer duplicates the unit
  resource tree; it serves catalogs, jars and sources from one service, and
  the Units library uses it for the definition preview.
- Unit implementations and resources live in `ecosystem-core-units`; `ecosystem`
  keeps the unit contracts, description repository, ecosystem source APIs and
  ground rendering wrapper. A runner downloads the ecosystem source/resources
  over REST into `~/.radar/runner/tmp/ecosystems/<name>`, loads only the unit
  jars named by that ecosystem in a child Spring context, renders the ground
  through `GroundRenderFactory`/`GroundService`, then closes the context and
  classloader and removes the temporary ecosystem. The runner no longer builds
  the ecosystem repository graph itself. Radar's full self-testing plan passes
  through this dynamic path.
- `radar-runner` replaces the in-Compose local runner. It runs as a standalone
  Spring Boot web/console application on port 8091, creates
  `~/.radar/ranner/config.yaml` and a local `~/.radar/ranner/cache`, attaches to
  radar-central by a generated runner id, and syncs unit/step jars from
  radar-hub with progress and cache size in its log. Docker/macOS is implemented
  under `backend/dockermac`; Docker Windows and Kubernetes have backend stubs.
- Projects have a CI/CD page where a runner is created with a type and a
  generated id. The runner attaches by that id; the page shows its status and
  the config id to copy. Unit extension jars are loaded through a disposable
  classloader when the runner starts a ground; step jars are cached and indexed
  for feature-scoped loading.
- A static `radar-hub` nginx service on port 8098 publishes ecosystem unit
  extension jars and JSON catalogs under `/extensions`; catalog entries use
  `groundType` for the ground family. Each unit is packaged as
  a self-contained jar with its renderer classes, `description.yaml`, Dockerfile,
  resources and `META-INF/unit.json`; the steps catalog lists every available
  radar step. Step extensions are packaged per step with their classes/resources
  and the Maven dependencies declared in each `definition.yaml`; those
  dependencies are downloaded and included in the jar. A Gradle build script
  regenerates all jars and catalogs.
- Organizations can own more than one project; the previous one-project limit
  and its database uniqueness constraint are removed.
- Git projects can be checked out from the project dialog. Radar reads
  `radar-config.yaml` for the name, id, branch and radar path, clones into one
  managed `.checkouts` directory, symlinks the radar folder into `projects/`, and
  keeps the checkout fresh through a GitLab webhook or an async checkout on
  project open. Each project has a settings page with repository URL, token,
  branch, radar path and webhook secret stored in the integration parameters.
  Drafts remain copies of the local checkout; applying a draft creates a branch,
  commits it and opens a GitLab merge request against the configured target
  branch, then returns the checkout to the target branch. If the push or merge
  request fails, the checkout is restored, the remote draft branch is cleaned
  up, and the draft stays available for a retry. Local folder projects keep the
  existing bind-mount flow.
- Projects now have named, server-side drafts: a draft is a physical copy of
  the project folder, every user can see, rename and delete it, and applying it
  reconciles the draft files back into the project. A created draft opens
  immediately; the open draft is marked with an eye icon, renamed with a pencil
  beside its name, and removed with a cross icon right after the pencil. Clicking
  the open-draft eye shows an Exit draft action. Physical draft folder names are
  no longer shown. While a draft is open, Features, Ecosystems and Plans
  each expose a compact + action; section counts are not shown. Changed, added and deleted
  files are marked in the feature, ecosystem and plan lists; the apply dialog
  lists every changed file, including resources, and Create MR is shown only for
  the open draft. Project items can be opened
  read-only without a draft, Save is disabled with an “open a draft first”
  tooltip, editors return to the project workspace, and plans can be run directly
  from the project page with a green play button. A plan row opens the editor on click (read-only or
  draft editing) and keeps a separate Run button. Topbar back actions were
  reduced to a compact Back button. The built-in `radar-project` is now a regular database
  record in a system organization.
- Published the Radar Feature Language (RFL) and plan specifications in
  `documentation/standard/`, linked from the README.
- The radar platform: a Spring Boot control plane (radar-central, ecosystem,
  execution-orchestrator, radar-runner, radar) behind nginx,
  backed by PostgreSQL and Flyway.
- Declarative ecosystems rendered into isolated Docker grounds, with a unit
  library for PostgreSQL, Kafka, GraphQL, REST, Chromium and docker-service
  images.
- Mocked services driven by resource files, so request matching and responses
  are defined in JSON.
- The Radar Feature Language (RFL): readable scenarios with a reusable step library,
  JSON/XML/SQL/Kafka assertions, aliases and plans.
- The web control room: grounds, projects, ecosystems, units, features, plans,
  steps library, AI console and settings. The AI console asks for a provider
  token before chat; Cancel returns to the Projects page.
- Every shipped scan step now includes a README beside its `definition.yaml`,
  with a plain-language description, parameters, a feature example and notes for
  the optional resource files.
- Versioned scan steps: each step has its own package and version, and features
  import every step they use (`import radar.core.http.get@1.0.0`) after the
  license; missing, duplicate or unknown imports fail the feature before it runs.
  Packages are free-form identifiers, so projects can define their own (for
  example `example.component@1.0.0`); radar's shipped steps use
  `radar.core.<family>.<step>`.
- Versioned ecosystem units: every version has its own classes and resources, and
  `version` is mandatory in ecosystem JSON (kafka 3.9.0, postgres 17, redis 7,
  mongodb 7, router 1.30.1, mock servers 1.0.0).
- Redis support: a prefillable Redis unit (txt commands or json key/value map) and
  a redis step family for CRUD, file values, polling and increment, covered by the
  radar self-testing plan.
- MongoDB support: a MongoDB 7 unit and a mongodb step family for insert, count,
  existence, field assertions, update, delete, clear and polling. Each step ships
  a README with parameters, feature examples and resource-file examples. The
  dedicated `radar-mongodb-testing` plan and the full self-testing plan cover the
  unit.
- A dependency-free Python CLI for ecosystems, features, plans and projects.
- The AI ecosystem factory and an MCP server, using a user-provided
  OpenAI-compatible provider.
- Local project workflow: scaffold a project, attach it and edit it from the UI
  while it stays a regular Git folder.
- Open-source packaging: Apache-2.0 license headers, a short macOS quick start
  and a control-room screenshot in the README.

### Changed
- Container images are now published for both `linux/amd64` and `linux/arm64`, so Apple Silicon runs the stack natively instead of through emulation.
- `radar install runner central` now registers a local runner in `radar-project`, starts it, waits for the runner to attach, and reports a complete installation.
- Consolidated `radar-hub` into one dependency-free Python service. It now serves extension catalogs, jars and unit/step source endpoints directly from `/extensions`; the separate `radar_hub_api` sidecar and nginx hub image were removed.
- The project page and the feature, plan and ecosystem editors use a project
  explorer that mirrors the real folder tree: `ecosystems`, `tests/features`,
  `tests/plans` and `tests/resources`, with every folder foldable without a
  reload or saved state. The project chevron folds only Settings and CI/CD.
  Features, plans and ecosystems open their normal editors; other project files
  open a resource page with the file name, size and an editable text body.
  Resource folders open a context menu for creating a subfolder or deleting the
  folder with its contents; protected folders have no delete action. The
  embedded resource panel was removed, and the navigation panel is wider and
  resizable.
- Project feature, plan and ecosystem rows shorten long paths from the beginning
  (`.../tail`) and reserve space for the plan run/Running control.
- Git import rewrites `localhost`, `127.0.0.1` and `[::1]` repository URLs to
  `host.docker.internal`, so a GitLab URL copied from the browser works inside
  the radar-central container.
- Git project import no longer scaffolds an example. It requires a committed
  `radar-config.yaml` and shows a dialog with the `radar gitlab-init` command
  when the repository has no radar configuration. The import form asks for the
  repository URL, token and branch; project name and radar path come from the
  config. `radar gitlab-init` is interactive, validates lowercase hyphenated
  project names, and writes the config at the repository root plus one
  ecosystem, one plan and one feature named after the project. The generated
  feature is `rest-api-answers-feature.rfl`, the plan is
  `<project>-full-cover-check.yaml`, and its parameters file is
  `http-get-request-params.json`. The radar folder defaults to `radar/`, keeping
  tests and ecosystems out of the repository root.
- Navigation icons, breadcrumbs and shell typography are now consistent across
  all pages; the Radar logo returns to Projects and the editor pages use the same
  readability scale as the rest of the control room.
- The project CI/CD page now lists available runners first, adds runners in a
  dialog, shows engine/type badges, and keeps the start command in a copyable
  terminal block (collapsed for attached runners).
- README now documents the Mac runner requirement in Quick start and lists the
  GitLab, plain Git, Windows/Kubernetes runner, AI authoring and editor roadmap.
- Quick start now explains that the Docker stack only starts the control room;
  a runner on the Mac is required to create grounds and execute features.
- Facility helpers now live in `radar-core-steps` and every step jar contains
  the facility classes for its family, so step jars no longer depend on a
  shared runtime facility folder. Step dependencies remain declared per step in
  `definition.yaml`; HTTP and Chromium declare Jackson explicitly.
- The runner now refreshes cached radar-hub jars when their remote size changes
  and extracts step resources under `~/.radar/ranner/cache/steps/scansteps`.
- Facility helpers now live in `radar-core-steps`. Every step jar includes the
  facility classes for its family, so a step can run from its jar without
  sharing facility logic with other steps. HTTP and Chromium definitions now
  declare Jackson explicitly; dependencies are already declared per step in
  `definition.yaml`.
- Feature, plan, resource and scan-step controllers/DTOs now live in
  `radar-central` (`com.ecosystem.radar.tests`). The `/tests-api` frontend
  proxy points to central, which uses the `radar` library and steps module to
  execute tests; `radar_tests` is no longer a Compose service.
- The Steps library now reads its catalog and definition source from
  radar-hub (`extensions/steps/catalog.json` and the jar-backed step source
  endpoint) instead of the radar tests API.
- Scan step implementations and `definition.yaml` resources live in
  `radar-core-steps`. The module packages each step with its declared Maven
  dependencies; `radar` keeps the parser, executor, facilities, controllers and
  test API, and includes the step module at runtime.
- `ecosystem` is a plain Java library now: its Spring Boot application class,
  HTTP controllers/DTOs, exception handler, application config and Dockerfile
  are gone. Ecosystem HTTP APIs and unit-catalog endpoints live in
  `radar-central`; rendering stays behind `GroundRenderFactory` for the runner.
- Radar Feature Language files now use the `.rfl` extension; the standard,
  README, plans, templates, API paths, UI links, tests and examples were updated.
- Renamed the control-plane module and Compose service from `core-facade`
  to `radar-central` / `radar_central`; the REST API, schema ownership and
  host port stay the same.
- The sidebar now starts with Projects and no longer exposes the Scan plans,
  Ecosystems or Features tabs. Clicking anywhere on a project row opens its
  project workspace; Plans are listed before Features. The plan editor no longer
  shows the resource-files panel.
- Projects uses the Bootstrap `boxes` icon in the navigation and on project rows. The Ground tab is
  now the Control panel with a radar icon; its active subtab
  is called Monitoring. The Eco units library navigation label is now Units
  library, and Steps library uses a test-step icon. Removed the standalone
  Features, Ecosystems and Scan plans pages; the project workspace and Control
  panel replace them. It shows active grounds (starting, stopping, up or
  failed) and running plans. Rows expand in place: grounds show
  components and state, while a plan shows its current feature, progress bar and
  every plan feature marked not run, running, passed or failed. A passed or
  failed feature expands into its scenarios, each scenario expands into its
  steps, and failed scenarios expose their step errors. The project workspace
  automatically expands its active plan with the same nested progress; completed
  plans are not retained as a second list of results.
- Split the Docker console into a clean `execution-orchestrator` (ground state,
  lifecycle, runner registry) and `radar-runner` (the
  `LocalDockerRunner` execution implementation).
- The execution-orchestrator keeps concrete runners in a repository with
  `RunnerDefinition`/`RunnerService`, executes through the cached runner and
  serializes commands per runner. HTTP runners live in
  `runners.runner.http`; the old registry service is now `RunnersRegistry`.
  The local runner follows the same split: `LocalDockerRunner` is metadata,
  `LocalDockerRunnerService` owns execution.
  Runner commands use `ecosystemUnit` instead of a Docker container name.
  Legacy console routes, environment names and frontend helpers were removed;
  unit logs are exposed only at `/api/grounds/{ground}/units/{unit}/logs`.

- Step names now consistently start with their family prefix (`json-...`, `body-...`,
  `redis-...`), and shared step helpers live under `facility/<family>/`.
- Named the language Radar Feature Language (RFL) (specification in progress) and rewrote
  the README around the product story — E2E scenarios, isolated grounds, quick start,
  project workflow — with a control-room screenshot, a ground diagram and an
  illustrated feature example.

### Fixed
- Grounds now report `UP` only after the test runner is attached to the ground
  network, and the runner detaches from stale ground networks before a plan runs.
- A plan now stops its final ecosystem ground after the last feature, so the
  last ground (for example `radar-database`) is not left running.
- The Control panel now refreshes the status of every ground every second, so
  short `STARTING` and `STOPPING` transitions are visible while a plan switches
  ecosystems.
- Grounds report `STOPPING` while they are being torn down, so short-lived
  transitions are visible instead of disappearing immediately.

- Repaired the Docker and radar module builds: removed a stale adapter-worker
  COPY, moved the AI image to Python 3.12, fixed a case-mismatched source file
  and added the missing SnakeYAML dependency.
