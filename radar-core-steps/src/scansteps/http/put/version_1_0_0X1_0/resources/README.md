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

# http-put

Send an HTTP PUT request with a JSON body and store the response in the step body.

## When to use

Use HTTP steps to call a service in the ground. A request stores its response body, status and headers for the following assertion steps.

## Step syntax

```text
Send HTTP PUT request to '{url: String}' with body '{body: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `url` | String | yes | Full target URL |
| `body` | File | yes | JSON body under tests/resources |

## Feature example

```text
import radar.core.http.put@1.0.0X1.0

Feature: http-put example

  Aliases:
    body: '/tests/resources/radar/http/order-updated.json'

  Scenario: Use http-put
    Given Send HTTP PUT request to 'http://orders:8080/orders' with body '$body'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `body` — `/tests/resources/radar/http/order-updated.json`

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
  "status": "paid"
}
```

## Notes

- The URL must be reachable from the feature executor. The request steps store the response body, status and headers for the following assertion steps.
- Replace the example unit names, file paths, table names and values with the ones from your project.
