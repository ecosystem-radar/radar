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

Use this assertion after a step that stores a JSON response body, such as an HTTP request or a SQL query.

## Step syntax

```text
Response body is JSON and has field '{path: String}' equal to request field '{field: String}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `path` | String | yes | Dot/array path in the JSON body |
| `field` | String | yes | Field under the recorded request variables |

## Feature example

```text
import radar.core.json.path-equals-request-field@1.0.0X1.0

Feature: json-path-equals-request-field example

  Scenario: Use json-path-equals-request-field
    Then Response body is JSON and has field 'orderId' equal to request field 'id'
```

## Resource files

This step takes its values directly from the feature and does not need a resource file. Long values can live in `tests/resources` when the parameter accepts a path.

## Example response

This is the shape of the response body the assertion expects to receive:

```json
{
  "orderId": "ORD-1001",
  "customer": "alice@example.test",
  "shipping": {
    "street": "742 Maple Avenue",
    "city": "Springfield",
    "state": "IL",
    "zip": "62704"
  },
  "items": [
    {
      "sku": "SKU-1001",
      "quantity": 2
    },
    {
      "sku": "SKU-1002",
      "quantity": 1
    }
  ],
  "status": "open"
}
```
## Notes

- The step reads the response body produced by the previous request or query. Paths use dot notation and array indexes, for example `customer.email` or `items.0.quantity`.
- Replace the example unit names, file paths, table names and values with the ones from your project.
