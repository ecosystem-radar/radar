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

# hello-world

A minimal standalone Radar project. One `http-rest-server` unit answers
`GET /hello`, and one feature verifies the status code and JSON response.

```text
HTTP GET /hello -> 200 {"message":"hello world"}
```

## Files

```text
radar-config.yaml
radar/
  ecosystems/
    definitions/hello-world-ecosystem.json
    resources/http/hello.json
  tests/
    features/showcase/hello-world.rfl
    plans/showcase/simple-plan-one-feature-only.yaml
    resources/showcase/http/hello-parameters.json
```

Radar files live under `radar/` in a repository; Radar IDs and UI paths omit
that prefix, for example `/tests/features/showcase/hello-world.rfl`.

## Run

Use a local Radar project and `--project`, or import this directory as a GitLab
project and use the generated `radar-config.yaml`:

```bash
radar project ls
radar plan run showcase/simple-plan-one-feature-only.yaml --project <project-id>
```

For the Git-imported project:

```bash
radar plan run tests/plans/showcase/simple-plan-one-feature-only.yaml \
  --project-config radar-config.yaml
```

In the UI, select **Hello world example plan** in the Plan selector and run it.
