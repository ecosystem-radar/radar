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

# mongodb-wait-for-document

Wait until a document matching a filter appears.

Use it when another service writes to MongoDB asynchronously. The step checks
every 250 ms and fails after the configured timeout.

## Parameters

| Parameter | Meaning |
| --- | --- |
| `seconds` | Maximum wait in seconds. |
| `collection` | MongoDB collection. |
| `filter` | JSON filter or a path to a JSON resource. |
| `connection` | MongoDB connection YAML under `tests/resources`. |

## Feature example

```text
import radar.core.mongodb.wait-for-document@1.0.0

Feature: Billing delivery
  Aliases:
    db: 'radar/mongodb/mongodb-connection.yaml'
    ada: 'radar/mongodb/filter.json'

  Scenario: Wait for the billing consumer
    Then Wait up to 10 seconds for MongoDB document in 'billing' matching '$ada' in '$db'
```

## Resource files

Use the same filter resource as the other MongoDB steps:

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
