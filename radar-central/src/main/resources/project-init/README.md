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

# Hello world radar project

A minimal radar project with a REST ecosystem and a plan.

## Structure

```text
radar/ecosystems/definitions/hello-world-ecosystem.json
radar/ecosystems/resources/http/hello.json
radar/tests/features/showcase/hello-world.rfl
radar/tests/plans/showcase/simple-plan-one-feature-only.yaml
radar/tests/resources/showcase/http/hello-parameters.json
```

The `radar/` folder is the fixed content root for Radar files inside the
repository. Radar IDs and UI paths omit it, for example `/tests/features/showcase/hello-world.rfl`.

The REST server exposes:

```text
GET /hello -> {"message":"hello world"}
```

## CLI

Run the installed CLI (one command per run). Local projects are selected by their project id:

```bash
radar project ls
radar plan ls --project <project-id>
radar plan run showcase/simple-plan-one-feature-only.yaml --project <project-id>
```

The project is available in the Radar UI, together with its features, plans and ecosystems.
