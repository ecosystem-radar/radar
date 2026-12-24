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

# json-path-equals-request-field

Assert that a response body field equals a recorded request field.

## When to use

Use this step in a radar scenario when its operation is needed.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `path` | yes | Dot/array path in the JSON body |
| `field` | yes | Field under the recorded request variables |

## Feature example

```text
import radar.core.json.path-equals-request-field@1.0.0X1.0

Feature: Example assertion step

  Scenario: Use the step
    Then Response body is JSON and has field '/user/name' equal to request field 'name'
```

Replace the example values with aliases or literals from your own project.

## Resource files

This step takes its values directly from the feature; it does not need a resource file. Long values can still live in `tests/resources` when the parameter accepts a path.
