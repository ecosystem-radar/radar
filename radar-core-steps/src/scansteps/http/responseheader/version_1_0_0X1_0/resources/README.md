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

# http-response-header

Assert an HTTP response header value from the last request.

## When to use

Use HTTP steps to call a service in the ground. A request stores its response body, status and headers for the following assertion steps.

## Step syntax

```text
HTTP response header "{name: String}" equals "{value: String}"
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `name` | String | yes | Response header name |
| `value` | String | yes | Expected header value |

## Feature example

```text
import radar.core.http.response-header@1.0.0X1.0

Feature: http-response-header example

  Scenario: Use http-response-header
    Then HTTP response header "Content-Type" equals "application/json"
```

## Resource files

This step takes its values directly from the feature and does not need a resource file. Long values can live in `tests/resources` when the parameter accepts a path.

## Notes

- The URL must be reachable from the feature executor. The request steps store the response body, status and headers for the following assertion steps.
- Replace the example unit names, file paths, table names and values with the ones from your project.
