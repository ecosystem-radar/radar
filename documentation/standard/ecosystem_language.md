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

# Ecosystem language

Status: published standard, version 1.0.

This document defines the ecosystem JSON document: a named set of units that
Radar renders into a Docker ground. It describes the common document shape and
rules. Unit-specific parameters are defined by each unit.

## 1. Scope

An ecosystem describes the services, infrastructure and resources a feature
runs against. A plan references an ecosystem, and Radar starts a fresh ground
from it for each feature run. The ecosystem does not contain steps or
assertions; those belong to [Radar Feature Language (RFL)](radar_language.md).

## 2. Files and identity

Ecosystem definitions live under a project's ecosystem definitions root:

```text
<project>/ecosystems/definitions/**/*.json
```

- Subfolders are allowed below `definitions/`.
- The extension must be `.json`.
- The file name without `.json` is the technical ecosystem ID and the last part
  of its public path, for example
  `/ecosystems/definitions/hello-world-ecosystem.json`.
- Use only lowercase letters, digits, `-` and `_` in the file name, and start
  with a lowercase letter or digit: `[a-z0-9][a-z0-9_-]*`. Spaces, dots and other
  characters are not supported. Radar validates new ecosystem files against this
  rule, and the file name is also used in the Docker Compose project name for
  the ground.
- The display name lives in `ecosystem.name`. It can contain any readable text
  and does not have to match the file name.
- Files are UTF-8 JSON.

## 3. Document shape

An ecosystem is a JSON object with two fixed top-level sections:

- `ecosystem`: metadata about the ecosystem. The required `name` field is the
  display text shown to users.
- `units`: the only place where units are declared. Each key is a free-form
  label for a group of units and its value is an array of units. Labels can
  contain spaces, for example `Demo web services`, `Databases` or `Message bus`.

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

Top-level unit arrays are not supported. A document must contain both
`ecosystem` and `units`, and every `units` section must be an array.

Each unit object has:

| Field | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. Use a unique lowercase hostname with letters, digits, `-` and `_`; spaces are not supported. |
| `type` | yes | Unit implementation type. |
| `version` | yes | Unit extension version. |

The `type` and `version` pair selects the unit implementation. Both must name a
registered unit. A missing `type`, missing `version` or unknown pair fails the
ecosystem load. The remaining fields depend on the unit. See the unit README or
Radar Hub for the parameters of a particular unit.

## 4. Resources

A unit can reference shared files under the project's ecosystem resources root:

```text
/ecosystems/resources/<path>
```

For example, an `http-rest-server` unit lists its request/response fixtures in
`calls`. Mount targets, prefill files and other resource parameters use the same
project-relative resource paths. All ecosystems in the project share one
`ecosystems/resources` root. The file path contract is defined in
[radar_paths.md](radar_paths.md).

## 5. Variables

String values in an ecosystem document can contain `{{NAME}}` placeholders. The
runner expands them before rendering the ground. Use `{{NAME|default}}` to
provide a fallback when a run variable is not set. See
[CI builds](../operations/ci-builds.md) for the variable contract.

## 6. Validation and execution

Radar loads the ecosystem as a set of units. Missing required fields, missing
required unit parameters or an invalid unit version fail the run. The plan then starts one Docker ground
with the declared units and executes the feature against it. Every run starts a
fresh ground. The plan format is defined in [radar_plan.md](radar_plan.md).

The fixed project layout is defined in
[project_structure.md](project_structure.md).
