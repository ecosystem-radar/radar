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

# mongodb-update

Update MongoDB documents matching a filter with a JSON update document.

## When to use

Use this step to prepare or inspect documents in a MongoDB collection in a ground.

## Step syntax

```text
Update MongoDB documents in '{collection: String}' matching '{filter: String}' with '{update: String}' in '{connection: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `collection` | String | yes | MongoDB collection |
| `filter` | String | yes | JSON filter or test resource path |
| `update` | String | yes | JSON update document, for example {"$set": {"name": "Jessica"}} |
| `connection` | File | yes | MongoDB connection YAML under tests/resources |

## Feature example

```text
import radar.core.mongodb.update@7X1.0

Feature: mongodb-update example

  Aliases:
    filter: '/tests/resources/radar/mongodb/customer-filter.json'
    update: '/tests/resources/radar/mongodb/customer-update.json'
    connection: '/tests/resources/radar/mongodb/customers-db.yaml'

  Scenario: Use mongodb-update
    Given Update MongoDB documents in 'customers' matching '$filter' with '$update' in '$connection'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `filter` — `/tests/resources/radar/mongodb/customer-filter.json`

```json
{
  "email": "alice@example.test"
}
```

### `update` — `/tests/resources/radar/mongodb/customer-update.json`

```json
{
  "$set": {
    "street": "118 Oak Street",
    "city": "Springfield"
  }
}
```

### `connection` — `/tests/resources/radar/mongodb/customers-db.yaml`

```yaml
host: mongodb
port: 27017
database: radar
```

## Notes

- The update resource is a normal MongoDB update document, for example with `$set`.
- Replace the example unit names, file paths, table names and values with the ones from your project.
