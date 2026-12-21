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

# radar-project

`radar-project` is the standard Radar project: a complete, ready-to-run example
of how ecosystems, Radar feature files and plans work together. It is the
quickest place to see Radar in action, and a safe workspace for your first
experiments.

It is also the project Radar uses for its own self-testing. The features and
plans are included here so you can read them, run them and borrow their
patterns for your own project.

## What is inside

- `ecosystems/` — definitions and resources for the stacks used by the examples:
  HTTP and gRPC services, PostgreSQL, MySQL, MongoDB, Redis, Kafka, Mailpit,
  Chromium and Docker services.
- `tests/features/` — short features that show how steps from the Radar step
  library are imported and combined.
- `tests/plans/` — plans that connect those features to the ecosystems they
  need. The development plans cover individual areas; the production plans run
  the broader regression suites.

## How to explore

Read a feature to see how a step is declared, how its parameters are passed and
what it checks. Then open a plan to see how features are ordered and which
ecosystem each one uses. Start a plan from **Runs**, or open a feature or plan in
the tree to inspect and edit it.

This project is a workshop, not a fixed fixture. Change an ecosystem, add a
feature, write a new plan or try to break something on purpose. Grounds are
isolated and disposable, so your experiments do not affect anything else.
`radar-project` itself cannot be deleted, but its files can be changed freely.

Use **edit file** above this description, or **Add Description** in the project
panel, to edit this README.
