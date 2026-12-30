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

# mongodb-field-equals

Assert a field of the first MongoDB document matching a filter.

## When to use

Use this step to prepare or inspect documents in a MongoDB collection in a ground.

## Step syntax

```text
MongoDB document in '{collection: String}' matching '{filter: String}' has field '{field: String}' equal to '{value: String}' in '{connection: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `collection` | String | yes | MongoDB collection |
| `filter` | String | yes | JSON filter or test resource path |
| `field` | String | yes | Document field |
| `value` | String | yes | Expected text value |
| `connection` | File | yes | MongoDB connection YAML under tests/resources |

## Feature example

```text
import radar.core.mongodb.field-equals@7X1.0

Feature: mongodb-field-equals example

  Aliases:
    filter: '/tests/resources/radar/mongodb/customer-filter.json'
    connection: '/tests/resources/radar/mongodb/customers-db.yaml'

  Scenario: Use mongodb-field-equals
    Then MongoDB document in 'customers' matching '$filter' has field 'street' equal to '742 Maple Avenue' in '$connection'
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
