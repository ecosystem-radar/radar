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

# json-response-body-items-equal-resource-any-order

Assert that the response body array equals a JSON resource ignoring order.

## When to use

Use this step in a radar scenario when its operation is needed.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `resource` | yes | Expected JSON array resource |

## Feature example

```text
import radar.core.json.response-body-items-equal-resource-any-order@1.0.0X1.0

Feature: Example assertion step

  Scenario: Use the step
    Then Response body is JSON and has items equal resource 'radar/assertion/message.json' in any order
```

Replace the example values with aliases or literals from your own project.

## Resource files

Resource paths are relative to `tests/resources` and are usually passed through feature aliases.

### `resource`

A JSON or XML resource:

```json
{"name": "Jessica"}
```

