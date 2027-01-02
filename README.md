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

<p align="center"><strong>Platform to run E2E tests that verify cross-service communication in isolated environments.</strong></p>

**Official website:** [ecosystem-radar.com](https://ecosystem-radar.com)

Real behaviour lives between services: a Kafka message is consumed, processed, stored, enriched and
finally shown in the frontend. Unit tests can't see that chain, and a shared dev environment makes the
result flaky. radar defines an **ecosystem** (the services and infrastructure a test needs), launches
it as an isolated **ground** (a fresh running copy of that **ecosystem**) inside Docker, and
verifies it with human-readable scenarios (see [RFL](documentation/standard/radar_language.md)).

**Available now:** Docker **grounds**, RFL **features**, plans, GitLab CI, runner, web UI, Radar Hub, CLI.

**Beta:** MCP API.

**In progress:** Kubernetes execution engine.

## Why radar

- **E2E, not unit tests.** Scenarios walk the whole flow from Kafka through service A, database and service B to the
  frontend, and assert at every hop, so a failure points at the service that broke the chain.
- **Isolated by default.** Every **feature** run (a single `.rfl` file and all its scenarios) gets its
  own fresh **ground** with a private network and fresh data. No shared dev server, no leftover state,
  no “works on my machine”.
- **Deterministic.** Seeded data and a repeatable setup make the same run produce the same result,
  locally and in CI.
- **CI-ready.** Easy to integrate with GitLab. During the build, run E2E tests against your project
  image and verify it works as intended alongside other microservices.
- **Simple to define.** One JSON **ecosystem** plus resource files. The UI offers autocompletion.
- **Readable checks.** Radar Feature Language (RFL) is close to human language, lives in `.rfl`
  files, and comes with a reusable **step** library and assertions for HTTP, SQL, Kafka, JSON, XML and
  many others. Explicit RFL **steps** and assertions make tests deterministic. Need an assertion for a
  database engine or protocol that is not in the standard library? Extensions live in Radar Hub, an
  extendable repository of **ecosystem** units and test **steps**.

## A real cross-service flow

![A payment flow across Kafka, a payment service, a database, a notification service, Redis and a mail service](documentation/images/payment-flow-slide.png)

Radar describes these components as one **ecosystem** and verifies the flow with a single **feature**.
Here is how a **feature** looks:

![Radar feature verifying the payment flow](documentation/images/payment-feature.webp)

For each run Radar starts all of these components in a fresh **ground** (an isolated environment in
Docker) and tears it down afterwards. Full example see here:
[examples/reference-project](examples/reference-project/README.md). For a
step-by-step GitLab integration tutorial, check
[examples/gitlab-java-example](examples/gitlab-java-example/README.md).

## Install

Docker is required to run the Radar platform and its UI (central). The runner is installed alongside it
and runs tests in Docker.

### Prerequisites

- **Docker** with Compose v2: [installation guide](https://docs.docker.com/get-docker/)
- **pipx**: [installation guide](https://pipx.pypa.io/stable/how-to/install-pipx.html)

### Ubuntu / Debian

```bash
pipx install radar-cli
radar --version
radar install runner central
```

[Full Debian / Ubuntu guide](documentation/install/debian.md)

### macOS

```bash
pipx install radar-cli
radar --version
radar install runner central
```

[Full macOS guide](documentation/install/macos.md)

## Run your first test

After the install commands finish, try Radar on the bundled **hello-world** project. This is the project to use for your first run:

1. Open **http://localhost:8092**.
2. Go to **Projects → hello-world**.
3. Select **Hello world example plan** in the **Plan** selector and press the **Run** button.
4. Follow the progress and results in the **Runs** panel.

The first run can take a few minutes while Docker downloads the unit images.

`hello-world` is a regular local project with one REST server, one feature and one plan. You can edit it or delete it from **Projects** at any time.

`radar-project` remains the larger built-in self-testing lab. Its ecosystems, features and plans are regular
project files: open them in the tree, change a check, add a new feature or plan, or try to break something on
purpose. Every run starts a fresh isolated ground, so experiments do not affect your machine or other
projects. The tests here are the same ones Radar uses for its own self-testing; they are included so you can
read real examples, run them and borrow the patterns for your own project.

## Hello world project explained

A minimal radar project has one **ecosystem**, one **feature** and one plan. The complete example is in
[examples/hello-world](examples/hello-world/README.md).

### 1. Ecosystem

An ecosystem is a JSON definition of the services and infrastructure a feature runs against, plus the resources that configure them. Read the [ecosystem language definition](documentation/standard/ecosystem_language.md).

The top-level `ecosystem` object contains the display name. Inside `units`, each key is a free-form label for a group of units, for example `Demo web services`; it can be named however you like. The `name` inside a unit is different: it is the hostname used by steps inside the ground, so use a valid lowercase hostname, not display text. `ecosystems/definitions/hello-world-ecosystem.json` defines a simple REST server that answers `GET /hello` with
`hello world`:

```json
{
  "ecosystem": {
    "name": "Hello world ecosystem"
  },
  "units": {
    "Demo web services": [
      {
        "name": "hello-world-rest-server",
        "type": "http-rest-server",
        "version": "1.0.0X1.0",
        "calls": ["/ecosystems/resources/http/hello.json"]
      }
    ]
  }
}
```

The server's behaviour is described in `ecosystems/resources/http/hello.json`:

```json
{
  "request": { "method": "GET", "path": "/hello" },
  "response": { "status": 200, "body": { "message": "hello world" } }
}
```

### 2. Feature file

A feature file is an RFL document that describes scenarios and assertions in readable steps. Read the [Radar Feature Language](documentation/standard/radar_language.md).

`tests/features/showcase/hello-world.rfl` calls the endpoint and asserts both the response status and the
body:

```text
import radar.core.http.get@1.0.0X1.0
import radar.core.http.status@1.0.0X1.0
import radar.core.json.path-equals@1.0.0X1.0

Feature: Hello world REST service
  Verify that the REST server answers hello world.

  Aliases:
    rest: 'http://hello-world-rest-server'

  Scenario: REST service answers hello world
    Given Send HTTP GET request to '$rest/hello'
        with parameters '/tests/resources/showcase/http/hello-parameters.json'
    Then HTTP response status equals '200'
    Then Response body is JSON and has field 'message' equal to 'hello world'
```

File references use the [project path contract](documentation/standard/radar_paths.md), and the fixed
[project structure](documentation/standard/project_structure.md) is a published standard.

Unit, library and **step** versions use `<product-version>X<adapter-version>`: for example
`1.35.1X1.0` is the adapter version 1.0 for Mailpit 1.35.1. The full mapping and update
rules are in [extension_versioning.md](documentation/standard/extension_versioning.md).

### 3. Plan file

A plan is a YAML document that links features to ecosystems for a run. Read the [radar plan format](documentation/standard/radar_plan.md).

`tests/plans/showcase/simple-plan-one-feature-only.yaml` links the **feature** to the **ecosystem**:

```yaml
name: show-case-plan
displayName: Hello world example plan
description: Starts the hello world ground with one REST server and verifies the hello world endpoint.
features:
  - feature: /tests/features/showcase/hello-world.rfl
    ecosystem: /ecosystems/definitions/hello-world-ecosystem.json
```

Each plan entry names a **feature** and the **ecosystem** it needs. When radar runs the plan, it launches a
fresh **ground** (the **ecosystem** inside Docker) and runs the test **steps** from the **feature** against
it to verify the result. A new **ground** is created for every **feature** run (one `.rfl` file and all its
scenarios).

Run it from the **Plan** selector in the UI, or from the CLI. Select the project explicitly:

```bash
radar project ls
radar plan run showcase/simple-plan-one-feature-only.yaml --project <project-id>
```

For a project with `radar-config.yaml`, replace `--project <project-id>` with
`--project-config radar-config.yaml` and use the plan path from that project.

## UI

Radar ships with a web UI for exploring projects, features, plans and ecosystems. Connect it to a
GitLab project, write and edit tests in the editor, and launch them from the interface, or trigger
the same runs from CI. **Add local project** creates an empty local project inside Radar with the
required `radar/` folders; add your first ecosystem, feature and plan in the editor or through MCP.

![The Radar feature editor showing the payment-email feature, temporary plan and run results](documentation/images/project-runs.webp)

## Radar Hub

Radar Hub is a searchable library of test steps and ecosystem units. Pick any from the library, check the docs, and use it in your E2E test.

![Radar Hub catalog showing extension categories, filters and test step cards](documentation/images/radar-hub.webp)

## Documentation

- [Radar Feature Language](documentation/standard/radar_language.md)
- [Project structure](documentation/standard/project_structure.md)
- [Project paths](documentation/standard/radar_paths.md)
- [Extension versioning](documentation/standard/extension_versioning.md)
- [CLI reference](cli/README.md)
- [Release and development switching (macOS)](documentation/operations/release-and-development.md)
- [GitLab integration and token scopes](documentation/operations/gitlab-integration.md)
- [CI builds](documentation/operations/ci-builds.md)
- [GitLab CI example project](examples/gitlab-java-example/README.md)
- [GitLab CI reference project](examples/reference-project/README.md)
- [Extension hub](documentation/operations/extension-hub.md)

## Roadmap

- Kubernetes execution engine: core runtime for running **grounds** on Kubernetes in addition to Docker.
- AI harnesses: connect an external model over MCP to create local projects, ecosystems and E2E tests.
- MCP API: deeper coverage of **ecosystems**, **features**, **steps**, plans and runs for external
  agents.
- Async runner: finer-grained control over **step** execution.
- System stabilisation and self-testing.
- Expanded **ecosystem** units library.
- Expanded test **steps** library.
- Code editor improvements: better navigation, completion and validation for RFL, plans and **ecosystems**.

## License

Released under the [Apache License 2.0](LICENSE). © 2026 Rikard Berg
&lt;rikardbergemail@gmail.com&gt;.
