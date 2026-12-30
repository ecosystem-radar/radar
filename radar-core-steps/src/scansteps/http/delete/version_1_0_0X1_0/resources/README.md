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

Send an HTTP DELETE request with query parameters and store the response in the step body.

## When to use

Use HTTP steps to call a service in the ground. A request stores its response body, status and headers for the following assertion steps.

## Step syntax

```text
Send HTTP DELETE request to '{url: String}' with parameters '{parameters: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `url` | String | yes | Full target URL |
| `parameters` | File | yes | Query parameters JSON under tests/resources |

## Feature example

```text
import radar.core.http.delete@1.0.0X1.0

Feature: http-delete example

  Aliases:
    parameters: '/tests/resources/radar/http/delete-parameters.json'

  Scenario: Use http-delete
    Given Send HTTP DELETE request to 'http://orders:8080/orders' with parameters '$parameters'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `parameters` — `/tests/resources/radar/http/delete-parameters.json`

```json
{
  "force": true
}
```

## Notes

- The URL must be reachable from the feature executor. The request steps store the response body, status and headers for the following assertion steps.
- GET and DELETE steps still require a query-parameter JSON file; put `{}` in that resource file when there are no query parameters.
- Replace the example unit names, file paths, table names and values with the ones from your project.
