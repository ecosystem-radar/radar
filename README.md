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

**End-to-end tests for flows that cross services — in isolated Docker environments.**

Real behaviour lives between services: a Kafka message is consumed, processed, stored, enriched and
finally shown in the frontend. Unit tests can't see that chain, and a shared dev environment makes the
result flaky. radar defines an **ecosystem** — the services and infrastructure a test needs — launches
it as an isolated **ground** with its own Docker network, and verifies it with human-readable scenarios.

![The radar control room](docs/control-room.png)

*A project in the control room: drafts, plans and features, ready to run against an isolated ground.*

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

![A ground: services in their own isolated network, with a scenario asserting every hop](docs/ground-flow.png)

*A ground follows the real flow — message in, enriched answer out — and the scenario checks each step,
not just the final response.*

## Install

The commands below use the latest release, **0.0.6**. When a new version tag is
published, update `RADAR_VERSION`, the package names and the install links in
this section. The release checklist lives in `release/README.md`.

### Ubuntu / Debian

Supported for the packaged runner: Ubuntu 24.04+ and Debian 12. The runner
package requires glibc 2.36. Docker Engine with Compose v2 is required for
central and the grounds.
Install it from the [Docker Engine for Ubuntu](https://docs.docker.com/engine/install/ubuntu/)
or [Docker Engine for Debian](https://docs.docker.com/engine/install/debian/) guide.

Install the CLI with pipx:

```bash
sudo apt-get update
sudo apt-get install -y pipx
pipx ensurepath
exec "$SHELL"
pipx install radar-cli
radar --version
```

Install the runner package. It bundles Java 21, but Docker is still required:

```bash
RADAR_VERSION=0.0.6
RADAR_ARTIFACT_VERSION=0_0_6
curl -fLO "https://github.com/rikard-berg/ecosystem-radar/releases/download/v${RADAR_VERSION}/radar-runner-${RADAR_ARTIFACT_VERSION}_debian_12_amd64.deb"
sudo apt-get install -y "./radar-runner-${RADAR_ARTIFACT_VERSION}_debian_12_amd64.deb"
```

Start central from the released source:

```bash
RADAR_VERSION=0.0.6
git clone --branch "v${RADAR_VERSION}" --depth 1 https://github.com/rikard-berg/ecosystem-radar.git
cd ecosystem-radar/docker
docker compose up -d --build
```

Open **http://localhost:8092**, create your account, then open **Projects →
radar-project → CI/CD**, add a runner and copy its id. Configure and start the
runner:

```bash
sudo nano /etc/radar-runner/radar-runner.env
# Set RADAR_RUNNER_ID and, if needed, RADAR_CENTRAL_URL.
radar-runner
```

Keep the runner process running while you use the control room.

### macOS

Install [Docker Desktop](https://www.docker.com/products/docker-desktop/), then the CLI:

```bash
brew install pipx
pipx ensurepath
exec zsh
pipx install radar-cli
radar --version
```

Install central from the released source:

```bash
RADAR_VERSION=0.0.6
git clone --branch "v${RADAR_VERSION}" --depth 1 https://github.com/rikard-berg/ecosystem-radar.git
cd ecosystem-radar/docker
docker compose up -d --build
```

The macOS runner currently runs from the checkout, because the packaged runner
is Linux-only. Install Java 21 and start it after adding a runner in **Projects
→ radar-project → CI/CD**:

```bash
cd ecosystem-radar
brew install openjdk@21
export JAVA_HOME="$(brew --prefix openjdk@21)"
./start-runner.sh --runner-id="<id>" --central-url="http://localhost:8090" \
  --runner-name="my-mac" --runner-type="docker-mac"
```

The runner needs Docker Desktop and Java 21. Keep it running while you use the
control room.

## Extension hub

The extension registry is available at **http://localhost:8098**. It publishes the unit jars and
catalogs under `/extensions`:

```text
/extensions/units/catalog.json
/extensions/units/docker/kafka-docker-v_3_9_0.jar
/extensions/steps/catalog.json
/extensions/steps/kafka/kafka-produce-v_1_0_0.jar
```

Rebuild the unit extensions and both catalogs with:

```bash
./radar-hub/scripts/build.sh
```

radar ships with **`radar-project`, its own self-testing project**. It uses the same building blocks as
any user project, so you can browse its ecosystems, features and plans, start a ground, run the
scenarios and copy it as an example.

## Create your own project

```bash
./start-cli.sh gitlab-init ~/code/my-project
./start-cli.sh project attach ~/code/my-project
```

`gitlab-init` asks for the project name, email, Git branch and radar folder (`radar` by default), writes
`radar-config.yaml` at the repository root and scaffolds one REST ecosystem, one plan and one
feature. Commit and push it, then import the repository in Radar with only its URL and token.
`project attach` mounts the folder into the running stack, registers the project and shows it in the
UI (the stack must be running; the CLI asks for your email once).

The project stays a plain folder. Keep it in Git — every edit you make in the UI lands as a normal file
change.

## Project structure

Every radar project uses the same skeleton. The `required` folders are part of it — create them even
when they are empty. Inside them, you decide how everything is organised.

```text
my-project/
├── ecosystems/                     # required — radar looks here for environments
│   └── example/                    # required — folder name = ecosystem name
│       ├── example.json            # required — file name = folder name
│       └── resources/              # required — any folders; files used by the ecosystem (may be empty)
│           └── http/hello.json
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
| `ecosystems/<name>/<name>.json` | nothing — the folder and file names must match |
| `ecosystems/<name>/resources/` | any folders and files, e.g. `http/hello.json`, `config/app.yaml` |
| `tests/features/` | any folders; each feature is one `.rfl` file with any name, e.g. `payments/checkout.rfl` |
| `tests/plans/` | any folders; each plan is one `.yaml` file with any name, e.g. `payments/checkout.yaml` |
| `tests/resources/` | any folders and files referenced by steps, e.g. `payments/http/create.json` |

You cannot rename the fixed folders (`ecosystems`, `tests`, `features`, `plans`, `resources`) or break
the `<name>/<name>.json` pairing. Everything below them is yours: split by domain, service or team.

Feature and plan names are free: `tests/features/payments/checkout.rfl` and
`tests/features/users/profile.rfl` are both valid — only the fixed folder, the extension and the
relative reference in a plan matter.

References are relative to those roots: ecosystem `calls`/`mounts` to the ecosystem's `resources/`, a
plan's `feature:` to `tests/features/`, and step resources to `tests/resources/`.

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
      "calls": ["http/hello.json"]
    }
  ]
}
```

`resources/http/hello.json` defines the request the server matches and the response it returns:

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
imports, aliases, background, scenarios, steps and step matching.

![The Vue feature editor with syntax highlighting for scenarios and steps](docs/scenario-example.png)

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
  - feature: example/rest-api-answers-feature.rfl
    ecosystem: example
```

Run it from **Scan plans** in the UI, or from the CLI (plan paths are prefixed with the project name):

```bash
./start-cli.sh plan run my-project/example/example-full-cover-check.yaml
```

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
