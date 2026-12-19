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

# mongodb-delete

Delete every document matching a filter.

The step fails if nothing matched, so it also checks that the expected data was
present before cleanup.

## Parameters

| Parameter | Meaning |
| --- | --- |
| `collection` | MongoDB collection. |
| `filter` | JSON filter or a path to a JSON resource. |
| `connection` | MongoDB connection YAML under `tests/resources`. |

## Feature example

```text
import radar.core.mongodb.delete@7X1.0
import radar.core.mongodb.delete@7X1.0

Feature: Billing cleanup
  Aliases:
    db: 'radar/mongodb/mongodb-connection.yaml'
    ada: 'radar/mongodb/filter.json'

  Scenario: Remove one customer
    Given Delete MongoDB documents from 'billing' matching '$ada' in '$db'
    Then MongoDB collection 'billing' has 0 documents matching '$ada' in '$db'
```

## Resource files

```json
// tests/resources/radar/mongodb/filter.json
{"customer": "Jessica"}
```

```yaml
# tests/resources/radar/mongodb/mongodb-connection.yaml
host: mongodb
port: 27017
database: radar
```
