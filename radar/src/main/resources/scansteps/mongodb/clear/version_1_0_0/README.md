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

# mongodb-clear

Delete every document in a collection.

Use it at the start of a scenario so the test is independent of previous runs.

## Parameters

| Parameter | Meaning |
| --- | --- |
| `collection` | MongoDB collection. |
| `connection` | MongoDB connection YAML under `tests/resources`. |

## Feature example

```text
import radar.core.mongodb.clear@1.0.0
import radar.core.mongodb.insert@1.0.0

Feature: Isolated billing scenario
  Aliases:
    db: 'radar/mongodb/mongodb-connection.yaml'
    customer: 'radar/mongodb/document.json'

  Scenario: Start from an empty collection
    Given Clear MongoDB collection 'billing' in '$db'
    Given Insert MongoDB document from '$customer' into collection 'billing' in '$db'
```

## Resource files

`clear` only needs the connection:

```yaml
# tests/resources/radar/mongodb/mongodb-connection.yaml
host: mongodb
port: 27017
database: radar
```
