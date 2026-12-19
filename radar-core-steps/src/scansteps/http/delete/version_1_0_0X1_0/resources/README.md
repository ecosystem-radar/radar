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

# http-delete

http-delete from the radar step library.

## When to use

Use this step to call or assert an HTTP service in a ground.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `url` | yes | Full target URL |
| `parameters` | yes | Query parameters JSON under tests/resources |

## Feature example

```text
import radar.core.http.delete@1.0.0X1.0

Feature: Example http step

  Scenario: Use the step
    Given Send HTTP DELETE request to 'http://example' with parameters 'radar/http/get/parameters.json'
```

Replace the example values with aliases or literals from your own project.

## Resource files

Resource paths are relative to `tests/resources` and are usually passed through feature aliases.

### `parameters`

A JSON body, query-parameter map, header map or expected response:

```json
{"name": "Jessica"}
```

