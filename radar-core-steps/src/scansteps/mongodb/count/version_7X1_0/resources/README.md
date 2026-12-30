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

# mongodb-count

Assert the number of MongoDB documents matching a JSON filter.

## When to use

Use this step to prepare or inspect documents in a MongoDB collection in a ground.

## Step syntax

```text
MongoDB collection '{collection: String}' has {count: String} documents matching '{filter: String}' in '{connection: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `collection` | String | yes | MongoDB collection |
| `count` | String | yes | Expected document count |
| `filter` | String | yes | JSON filter or test resource path |
| `connection` | File | yes | MongoDB connection YAML under tests/resources |

## Feature example

```text
import radar.core.mongodb.count@7X1.0

Feature: mongodb-count example

  Aliases:
    filter: '/tests/resources/radar/mongodb/customer-filter.json'
    connection: '/tests/resources/radar/mongodb/customers-db.yaml'

  Scenario: Use mongodb-count
    Then MongoDB collection 'customers' has 2 documents matching '$filter' in '$connection'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `filter` — `/tests/resources/radar/mongodb/customer-filter.json`

```json
{
  "email": "alice@example.test"
}
```

### `connection` — `/tests/resources/radar/mongodb/customers-db.yaml`

```yaml
host: mongodb
port: 27017
database: radar
```

## Notes

- `filter` is a JSON filter document or a path to a JSON resource containing one. Use the connection file for the MongoDB unit in your ecosystem.
- Replace the example unit names, file paths, table names and values with the ones from your project.
