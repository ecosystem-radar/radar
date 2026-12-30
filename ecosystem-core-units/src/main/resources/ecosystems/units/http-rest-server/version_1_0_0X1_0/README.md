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

# http-rest-server

Fixture-backed HTTP REST server with request/response call files.

## When to use

Use this unit to run a small fixture-backed HTTP service in a ground without building a real application.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |
| `calls` | yes | Request/response fixture paths under the ecosystem resources. |
| `port` | no | Optional published host port. Leave unset to avoid host port conflicts. |

## Ecosystem example

```json
{
  "name": "http-server",
  "type": "http-rest-server",
  "version": "1.0.0X1.0",
  "calls": [
    "/ecosystems/resources/http/orders.json"
  ]
}
```

## Resource files

### HTTP fixture — `/ecosystems/resources/http/orders.json`

A fixture contains one request matcher and one response:

```json
{
  "request": {
    "method": "GET",
    "path": "/orders/ORD-1001",
    "query": { "status": "open" }
  },
  "response": {
    "status": 200,
    "body": {
      "orderId": "ORD-1001",
      "customer": "alice@example.test",
      "status": "open"
    }
  }
}
```

## Notes

- HTTP REST server listens on port 80 inside the ground. The unit name is the hostname used by HTTP steps.
- Fixture call files are matched by method, path, query, headers and body. The first matching fixture returns its response.
- A call file must contain both `request` and `response`. Missing fixtures return HTTP 404.
