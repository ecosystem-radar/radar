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

Update every document matching a filter using a MongoDB update document.

Use normal update operators such as `$set`, `$inc` or `$unset`. The step fails if
the update matches no documents.

## Parameters

| Parameter | Meaning |
| --- | --- |
| `collection` | MongoDB collection. |
| `filter` | JSON filter or a path to a JSON resource. |
| `update` | Mongo update JSON or a path to a JSON resource. |
| `connection` | MongoDB connection YAML under `tests/resources`. |

## Feature example

```text
import radar.core.mongodb.update@1.0.0
import radar.core.mongodb.field-equals@1.0.0

Feature: Billing update
  Aliases:
    db: 'radar/mongodb/mongodb-connection.yaml'
    ada: 'radar/mongodb/filter.json'
    update: 'radar/mongodb/update.json'

  Scenario: Change the amount
    Given Update MongoDB documents in 'billing' matching '$ada' with '$update' in '$db'
    Then MongoDB document in 'billing' matching '$ada' has field 'amount' equal to '99' in '$db'
```

## Resource files

`update.json` should contain a valid MongoDB update document:

```json
{
  "$set": {
    "amount": 99,
    "active": false
  }
}
```

`filter.json`:

```json
{"customer": "Jessica"}
```

```yaml
# tests/resources/radar/mongodb/mongodb-connection.yaml
host: mongodb
port: 27017
database: radar
```
