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

# mongodb-insert

Insert one JSON document into a MongoDB collection.

Use it to prepare a database state before a query, API call or assertion. The
document is parsed as a MongoDB document, so numbers and booleans keep their
types.

## Parameters

| Parameter | Meaning |
| --- | --- |
| `document` | Inline JSON or a path to a JSON resource containing one document. |
| `collection` | Target collection. |
| `connection` | MongoDB connection YAML under `tests/resources`. |

## Feature example

```text
import radar.core.mongodb.insert@1.0.0

Feature: Billing storage
  Aliases:
    db: 'radar/mongodb/mongodb-connection.yaml'
    customer: 'radar/mongodb/document.json'

  Scenario: Store a customer
    Given Insert MongoDB document from '$customer' into collection 'billing' in '$db'
```

The document resource can contain:

```json
{
  "customer": "Jessica",
  "amount": 42,
  "active": true
}
```

## Resource files

The connection must point at the MongoDB unit started by the ecosystem:

```yaml
# tests/resources/radar/mongodb/mongodb-connection.yaml
host: mongodb
port: 27017
database: radar
```

`document` may be inline (`'{"customer":"Jessica"}'`) or a reusable resource as in
the example above.
