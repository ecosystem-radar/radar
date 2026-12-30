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

## When to use

Use this step to prepare or inspect documents in a MongoDB collection in a ground.

## Step syntax

```text
Insert MongoDB document from '{document: String}' into collection '{collection: String}' in '{connection: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `document` | String | yes | JSON document or test resource path |
| `collection` | String | yes | MongoDB collection |
| `connection` | File | yes | MongoDB connection YAML under tests/resources |

## Feature example

```text
import radar.core.mongodb.insert@7X1.0

Feature: mongodb-insert example

  Aliases:
    document: '/tests/resources/radar/mongodb/customer.json'
    connection: '/tests/resources/radar/mongodb/customers-db.yaml'

  Scenario: Use mongodb-insert
    Given Insert MongoDB document from '$document' into collection 'customers' in '$connection'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `document` — `/tests/resources/radar/mongodb/customer.json`

```json
{
  "id": 1,
  "full_name": "Alice Morgan",
  "email": "alice@example.test",
  "street": "742 Maple Avenue",
  "city": "Springfield",
  "state": "IL",
  "zip": "62704",
  "active": true
}
```

### `connection` — `/tests/resources/radar/mongodb/customers-db.yaml`

```yaml
host: mongodb
port: 27017
database: radar
```

## Notes

- MongoDB insert accepts one document per step. Repeat the step with another document resource when you need several documents.
- Replace the example unit names, file paths, table names and values with the ones from your project.
