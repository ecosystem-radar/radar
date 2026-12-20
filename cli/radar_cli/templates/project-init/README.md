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
radar/tests/features/example/hello-world.rfl
radar/tests/plans/example/simple-plan-one-feature-only.yaml
radar/tests/resources/example/http/hello-parameters.json
```

The `radar/` folder is the fixed content root for Radar files inside the
repository. Radar IDs and UI paths omit it, for example `/tests/features/example/hello-world.rfl`.

The REST server exposes:

```text
GET /hello -> {"message":"hello world"}
```

## CLI

Commit and push these files, then import the repository from the Radar Projects page.
Run the plan from the UI or from the installed CLI:

```bash
radar plan ls
radar plan run example/simple-plan-one-feature-only.yaml
```

After importing, the project appears in the Radar Projects page and the
Features, Plans and Ecosystems pages with its project filter.
