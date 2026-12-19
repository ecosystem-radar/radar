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

Find the first document matching a filter and assert one of its fields.

The field is compared as text. Numbers and booleans therefore use their MongoDB
text form, for example `42` and `false`.

## Parameters

| Parameter | Meaning |
| --- | --- |
| `collection` | MongoDB collection. |
| `filter` | JSON filter or a path to a JSON resource. |
| `field` | Field to read from the first matching document. |
| `value` | Expected text value. |
| `connection` | MongoDB connection YAML under `tests/resources`. |

## Feature example

```text
import radar.core.mongodb.field-equals@7X1.0
import radar.core.mongodb.field-equals@7X1.0

Feature: Billing fields
  Aliases:
    db: 'radar/mongodb/mongodb-connection.yaml'
    customer: 'radar/mongodb/document.json'
    ada: 'radar/mongodb/filter.json'

  Scenario: Customer amount
    Given Insert MongoDB document from '$customer' into collection 'billing' in '$db'
    Then MongoDB document in 'billing' matching '$ada' has field 'amount' equal to '42' in '$db'
    And MongoDB document in 'billing' matching '$ada' has field 'active' equal to 'true' in '$db'
```

## Resource files

`document.json` is the inserted row, `filter.json` selects it:

```json
{"customer": "Jessica", "amount": 42, "active": true}
```

```json
{"customer": "Jessica"}
```

```yaml
# tests/resources/radar/mongodb/mongodb-connection.yaml
host: mongodb
port: 27017
database: radar
```
