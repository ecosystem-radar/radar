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

# Example radar project

A minimal radar project with a REST ecosystem and a plan.

## Structure

```text
ecosystems/example/example.json
ecosystems/example/resources/http/hello.json
tests/features/example/rest-api-answers-feature.rfl
tests/plans/example/example-full-cover-check.yaml
tests/resources/example/http/http-get-request-params.json
```

The REST server exposes:

```text
GET /hello -> {"message":"hello world"}
```

## CLI

Run the Python CLI from the radar repository (one command per run):

```bash
# commit and push, then import the repository from the Radar Projects page
./start-cli.sh plan ls
./start-cli.sh plan start example/example-full-cover-check.yaml
```

After importing, the project appears in the Radar Projects page and the
Features, Plans and Ecosystems pages with its project filter.
