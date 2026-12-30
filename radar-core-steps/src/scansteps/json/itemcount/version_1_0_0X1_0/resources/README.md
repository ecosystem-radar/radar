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

# json-response-body-has-items

Assert the number of items in the response body array.

## When to use

Use this assertion after a step that stores a JSON response body, such as an HTTP request or a SQL query.

## Step syntax

```text
Response body is JSON and has '{count: String}' items
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `count` | String | yes | Expected item count |

## Feature example

```text
import radar.core.json.response-body-has-items@1.0.0X1.0

Feature: json-response-body-has-items example

  Scenario: Use json-response-body-has-items
    Then Response body is JSON and has '2' items
```

## Resource files

This step takes its values directly from the feature and does not need a resource file. Long values can live in `tests/resources` when the parameter accepts a path.

## Example response

This is the shape of the response body the assertion expects to receive:

```json
[
  {
    "orderId": "ORD-1001",
    "customer": "alice@example.test",
    "status": "open"
  },
  {
    "orderId": "ORD-1002",
    "customer": "daniel@example.test",
    "status": "paid"
  }
]
```
## Notes

- The step reads the response body produced by the previous request or query. Paths use dot notation and array indexes, for example `customer.email` or `items.0.quantity`.
- Replace the example unit names, file paths, table names and values with the ones from your project.
