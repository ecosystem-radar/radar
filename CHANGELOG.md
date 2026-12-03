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

## [0.0.1] - unreleased

Planned first public release; the date is still open.

### Added

- The radar platform: a Spring Boot control plane (core-facade, ecosystem,
  docker-compose-console, radar) behind nginx, with PostgreSQL and Flyway.
- Declarative ecosystems: JSON definitions rendered into Docker Compose grounds
  with isolated networks, generated ports and disposable containers.
- A unit library: PostgreSQL, Kafka, GraphQL, HTTP REST, Chromium and
  docker-service for real microservice images.
- Mocked services backed by resource files, so request matching and responses
  are defined in JSON instead of code.
- The radar scenario language: close-to-human-language `.feature` files with a
  reusable step library, JSON/XML/SQL/Kafka assertions, aliases and plans.
- A web control room: grounds, projects, ecosystems, units, features, scan plans,
  steps library, AI console and settings.
- A dependency-free Python CLI for ecosystems, features, plans, projects and
  attachments.
- The AI ecosystem factory and an MCP server for external agents, using a
  user-provided OpenAI-compatible provider.
- Local project workflow: `project init` scaffolding and `project attach` to
  edit a project from the web UI while it stays a regular folder in Git.
- Apache-2.0 license headers on all source files, with the license held by
  Rikard Berg.
- A README with the macOS quick start, the ecosystem/resource model, custom
  microservice images and the project workflow.
- An animated demo GIF in the README: one JSON ecosystem (mocked REST server and
  PostgreSQL), a ground, and a passing plan.

### Changed

- The feature language is now named **radar scenario language** across the
  README, module docs, FAQ, editor and code comments.
- The README was rewritten around the Docker quick start, and the internal
  project references were removed.

### Fixed

- `radar_docker_console` image build: removed a stale `adapter-worker` COPY left
  over from the original monorepo.
- AI image: built on Python 3.12 and defaults to the agent server instead of
  Celery.
- `radar` module build: renamed a case-mismatched source file that stopped
  Lombok annotation processing, and declared the missing SnakeYAML dependency.
