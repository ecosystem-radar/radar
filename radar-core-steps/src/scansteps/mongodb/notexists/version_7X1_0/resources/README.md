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

# mongodb-not-exists

Assert that no document in a collection matches a JSON filter.

Use it after delete or clear steps, or to prove that a rejected operation did not
store anything.

## Parameters

| Parameter | Meaning |
| --- | --- |
| `collection` | MongoDB collection. |
| `filter` | JSON filter or a path to a JSON resource. |
| `connection` | MongoDB connection YAML under `tests/resources`. |

## Feature example

```text
import radar.core.mongodb.not-exists@7X1.0
import radar.core.mongodb.not-exists@7X1.0

Feature: Billing deletion
  Aliases:
    db: 'radar/mongodb/mongodb-connection.yaml'
    ada: 'radar/mongodb/filter.json'

  Scenario: Deleted customer is gone
    Given Delete MongoDB documents from 'billing' matching '$ada' in '$db'
    Then MongoDB collection 'billing' has no document matching '$ada' in '$db'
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
