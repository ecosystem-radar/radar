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

# mongodb-exists

Assert that at least one document in a collection matches a JSON filter.

Use it when the exact count is not important; for example, when an API creates a
record asynchronously and you only need to know that it appeared.

## Parameters

| Parameter | Meaning |
| --- | --- |
| `collection` | MongoDB collection. |
| `filter` | JSON filter or a path to a JSON resource. |
| `connection` | MongoDB connection YAML under `tests/resources`. |

## Feature example

```text
import radar.core.mongodb.insert@1.0.0
import radar.core.mongodb.exists@1.0.0

Feature: Billing presence
  Aliases:
    db: 'radar/mongodb/mongodb-connection.yaml'
    customer: 'radar/mongodb/document.json'
    ada: 'radar/mongodb/filter.json'

  Scenario: Customer exists
    Given Insert MongoDB document from '$customer' into collection 'billing' in '$db'
    Then MongoDB collection 'billing' has a document matching '$ada' in '$db'
```

## Resource files

Use a filter resource when the same filter is used in several steps:

```json
{"customer": "Jessica"}
```

```yaml
# tests/resources/radar/mongodb/mongodb-connection.yaml
host: mongodb
port: 27017
database: radar
```
