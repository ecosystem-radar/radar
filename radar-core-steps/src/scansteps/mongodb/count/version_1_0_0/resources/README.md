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

Assert how many documents in a collection match a JSON filter.

Use it for exact counts, for example after inserting two rows or after deleting
one of them. A mismatch fails the step with the expected and actual counts.

## Parameters

| Parameter | Meaning |
| --- | --- |
| `collection` | MongoDB collection. |
| `count` | Expected number of documents. |
| `filter` | JSON filter or a path to a JSON resource. Use `{}` for all documents. |
| `connection` | MongoDB connection YAML under `tests/resources`. |

## Feature example

```text
import radar.core.mongodb.insert@1.0.0
import radar.core.mongodb.count@1.0.0

Feature: Billing count
  Aliases:
    db: 'radar/mongodb/mongodb-connection.yaml'
    customer: 'radar/mongodb/document.json'
    ada: 'radar/mongodb/filter.json'

  Scenario: One customer is stored
    Given Insert MongoDB document from '$customer' into collection 'billing' in '$db'
    Then MongoDB collection 'billing' has 1 documents matching '$ada' in '$db'
    And MongoDB collection 'billing' has 1 documents matching '{}' in '$db'
```

## Resource files

`filter.json` can hold the filter once and be reused by count, exists, update,
delete and field assertions:

```json
{"customer": "Jessica"}
```

The connection file:

```yaml
host: mongodb
port: 27017
database: radar
```
