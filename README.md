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

<p align="center"><img src="brand/radar-icon-128.png" width="92" alt="radar logo"></p>

<h1 align="center">Ecosystem Radar</h1>

**End-to-end tests for flows that cross services — in isolated Docker environments.**

Real behaviour lives between services: a Kafka message is consumed, processed, stored, enriched and
finally shown in the frontend. Unit tests can't see that chain, and a shared dev environment makes the
result flaky. radar defines an **ecosystem** — the services and infrastructure a test needs — launches
it as an isolated **ground** with its own Docker network, and verifies it with human-readable scenarios.

![The radar control room](documentation/images/control-room.png)

*A project in the control room: plans and features, ready to run against an isolated ground.*

## Why radar

- **E2E, not unit tests.** Scenarios walk the whole flow — Kafka → service A → database → service B →
  frontend — and assert at every hop, so a failure points at the service that broke the chain.
- **Isolated by default.** Every test run gets its own ground with a private Docker network and fresh
  data. No shared dev server, no leftover state, no “works on my machine”.
- **Deterministic.** Seeded data and a repeatable setup make the same run produce the same result,
  locally and in CI.
- **CI-ready direction.** Running grounds inside a CI/CD pipeline is the next milestone (part of the
  implementation plan); the ecosystems and scenarios are designed to run there unchanged.
- **Simple to define.** One JSON ecosystem plus resource files. The UI offers autocompletion, and the
  built-in AI assistant can draft ecosystems and scenarios with you.
- **Readable checks.** Radar Feature Language (RFL) — close to human language — used in `.rfl` files, with a reusable step library
  and assertions for HTTP, GraphQL, SQL, Kafka, JSON and XML.

![A ground: services in their own isolated network, with a scenario asserting every hop](documentation/images/ground-flow.png)

*A ground follows the real flow — message in, enriched answer out — and the scenario checks each step,
not just the final response.*

## Install

### Ubuntu / Debian

```bash
pipx install radar-cli
radar install runner central
```

[Full Debian / Ubuntu guide](documentation/install/debian.md)

### macOS

```bash
pipx install radar-cli
radar install runner central
```

[Full macOS guide](documentation/install/macos.md)

## Create your own project

```bash
./start-cli.sh gitlab-init ~/code/my-project
```

`gitlab-init` asks for the project name, email, Git branch and radar folder (`.` by default; radar files live at the repository root), writes
`radar-config.yaml` at the repository root and scaffolds one REST ecosystem, one plan and one
feature. Commit and push it, then import the repository from **Projects → Add GitLab project** with its URL
and token. Local projects can be created directly from **Projects → Add local project**. Projects are stored in the `radar_projects` Docker volume; no local folder is mounted.

The project stays a plain Git repository. Radar stores its working copy in the
`radar_projects` Docker volume; the source of truth remains Git.

Every project is a Git repository with one worktree per branch. The branch selector beside the run button defaults to the main branch; branch ids are selected in the UI and passed to the API separately from file ids. Main is read-only and changes only by merging a local work branch or in GitLab. For local projects, merging the single work branch removes it automatically; for GitLab projects radar commits and pushes non-main branches but leaves merges to GitLab.


## Project structure

Every radar project uses the same skeleton. The `required` folders are part of it — create them even
when they are empty. Inside them, you decide how everything is organised.

```text
my-project/
├── ecosystems/                     # required — radar looks here for environments
│   ├── definitions/                # required — any folders; *.json ecosystem files (may be empty)
│   │   └── example.json
│   └── resources/                  # required — shared by all ecosystems; any folders/files (may be empty)
│       └── http/hello.json
├── tests/                          # required — scenarios and their data
│   ├── features/                   # required — any folders; *.rfl files (may be empty)
│   │   └── example/rest-api-answers-feature.rfl
│   ├── plans/                      # required — any folders; *.yaml files (may be empty)
│   │   └── example/example-full-cover-check.yaml
│   └── resources/                  # required — any folders; files used by steps (may be empty)
│       └── example/http/http-get-request-params.json
└── README.md                       # optional
```

### What is fixed, and what you can organise

| Fixed path | You organise inside |
| --- | --- |
| `ecosystems/definitions/` | any folders; each ecosystem is one `.json` file with any name, e.g. `services/http.json` |
| `ecosystems/resources/` | any folders and files shared by every ecosystem, e.g. `http/hello.json`, `config/app.yaml` |
| `tests/features/` | any folders; each feature is one `.rfl` file with any name, e.g. `payments/checkout.rfl` |
| `tests/plans/` | any folders; each plan is one `.yaml` file with any name, e.g. `payments/checkout.yaml` |
| `tests/resources/` | any folders and files referenced by steps, e.g. `payments/http/create.json` |

You cannot rename the fixed folders (`ecosystems`, `definitions`, `tests`, `features`, `plans`, `resources`).
Everything below them is yours: split by domain, service or team. Ecosystem definitions may live in
arbitrary subfolders under `ecosystems/definitions/`; all ecosystems share one `ecosystems/resources/` root.

Feature and plan names are free: `tests/features/payments/checkout.rfl` and
`tests/features/users/profile.rfl` are both valid — only the fixed folder, the extension and the
relative reference in a plan matter.

References inside project files are project-relative paths beginning with `/`: ecosystem
`calls`/`mounts` use `/ecosystems/resources/...`, a plan's `feature:` uses `/tests/features/...`, and
step resources use `/tests/resources/...`.

The smallest useful project has one ecosystem and at least one feature; the plans and resources folders
can start empty.

## The example project

`init` creates one ecosystem with a mocked REST server, plus a feature and a plan that check it.

### Ecosystem and resources

An ecosystem is JSON; this one starts a mock REST server. Every unit declares its `version`, and each
version is a separate unit implementation:

```json
{
  "name": "example",
  "http-rest-servers": [
    {
      "name": "example-rest",
      "type": "http-rest-server",
      "version": "1.0.0",
      "calls": ["/ecosystems/resources/http/hello.json"]
    }
  ]
}
```

`ecosystems/resources/http/hello.json` defines the request the server matches and the response it returns:

```json
{
  "request": { "method": "GET", "path": "/hello" },
  "response": { "status": 200, "body": { "message": "hello world" } }
}
```

## Feature

A feature is a `.rfl` file under `tests/features/` — any folder, any file name. For example
`tests/features/example/rest-api-answers-feature.rfl`.

A feature contains one or more **scenarios**; a scenario is a sequence of **steps** (`Given`, `When`,
`Then`, `And`, `But`). Each step comes from the step library and receives its inputs as quoted
resources. Every step must be imported by package and version at the top of the file, after the
license header — imports pin the step version, so existing features keep working when a new step
version is added. radar's shipped steps use `radar.core.<family>.<step>@1.0.0`; the language places
no restriction on package names, so your own steps can use a package such as `example.component`.

The language is called **Radar Feature Language (RFL)** and is used in `.rfl` files. Its definition is published in
[documentation/standard/radar_language.md](documentation/standard/radar_language.md) — covering
imports, aliases, background, scenarios, steps and step matching. File references use the
[project path contract](documentation/standard/radar_paths.md): internal ids include the project id,
file operations also receive a branch id, and feature, plan and test-step documents use
branch-relative project paths starting with `/`.

![The Vue feature editor with syntax highlighting for scenarios and steps](documentation/images/scenario-example.png)

## Step library

Scenarios are built from reusable steps — you pick steps instead of writing code. The library covers
what a scenario usually needs to touch:

- **Databases** — insert, read, query and clean rows; PostgreSQL and MySQL 8.4.
- **Kafka** — produce, poll, read, list topics, and assert keys and values.
- **Redis** — set, read, delete and increment keys; text or file values; polling; prefilled
  from `.txt` commands or a `.json` key/value map.
- **MongoDB** — insert, count, find, update, delete and clear documents; field assertions and polling.
- **HTTP** — GET/POST/PUT/DELETE, status codes, request and response headers.
- **GraphQL** — queries, mutations and polling.
- **gRPC** — standard health-service checks against a gRPC unit.
- **Browser** — open a page and assert its title or text in a real Chromium.
- **JSON / XML** — path assertions, field counts, whole-resource comparison.

The Docker services a ground runs — PostgreSQL, MongoDB, Kafka, Redis, Chromium, your own images — are declared in the
ecosystem; the steps talk to them by name. The full list is in the UI under **Steps library**.

Step names are prefixed by family — `http-get`, `json-path-equals`, `kafka-produce`,
`postgresql-insert` — so scenarios and the library stay predictable.

## Plan

A plan is a `.yaml` file under `tests/plans/` (any folder, any name). It runs features against the
ecosystems they need, in order. The complete plan format is defined in
[documentation/standard/radar_plan.md](documentation/standard/radar_plan.md):

```yaml
name: example-project
displayName: Example REST project plan
description: Starts the example REST ground and verifies the hello world endpoint.
features:
  - feature: /tests/features/example/rest-api-answers-feature.rfl
    ecosystem: /ecosystems/definitions/example.json
```

Run it from **Scan plans** in the UI, or from the CLI (plan paths are prefixed with the project name):

```bash
./start-cli.sh plan run my-project/example/example-full-cover-check.yaml
```

## Documentation

- [Release and development switching (macOS)](documentation/operations/release-and-development.md)
- [Extension hub](documentation/operations/extension-hub.md)

## Roadmap

- GitLab integration — merge requests, pipelines and test results in one flow.
- Plain Git integration — run radar from any Git remote without GitLab.
- Windows runner — the same runner workflow on Windows.
- Kubernetes runner — run grounds and features inside a Kubernetes cluster.
- AI-assisted test plans and steps — generate them from the ecosystem and its resources.
- Code editor improvements — better navigation, completion and validation for RFL, plans and ecosystems.

## License

Released under the [Apache License 2.0](LICENSE). © 2026 Rikard Berg
&lt;rikardbergemail@gmail.com&gt;.
