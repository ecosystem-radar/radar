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

# mysql-insert

Insert one or more JSON rows into a MySQL table. The step lets a scenario add new records to a table: rows are declared as JSON in a resource file, and each object in the file becomes one row.

## When to use

Use this step to prepare or inspect a MySQL database in a ground.

## Step syntax

```text
Insert into sql database '{database: File}' table '{table: String}' from resource '{resource: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `database` | File | yes | Path to a database connection YAML under tests/resources |
| `table` | String | yes | Target table name |
| `resource` | File | yes | JSON file under tests/resources |

## Feature example

```text
import radar.core.mysql.insert@8.4X1.0

Feature: mysql-insert example

  Aliases:
    db: '/tests/resources/radar/mysql/customers-db.yaml'
    resource: '/tests/resources/radar/sql/customers.json'

  Scenario: Use mysql-insert
    Given Insert into sql database '$db' table 'customers' from resource '$resource'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `database` — `/tests/resources/radar/mysql/customers-db.yaml`

```yaml
url: jdbc:mysql://mysql-db:3306/customers?useSSL=false&allowPublicKeyRetrieval=true
username: radar
password: radar
```

### `resource` — `/tests/resources/radar/sql/customers.json`

```json
[
  {
    "id": 1,
    "full_name": "Alice Morgan",
    "email": "alice@example.test",
    "street": "742 Maple Avenue",
    "city": "Springfield",
    "state": "IL",
    "zip": "62704",
    "active": true
  },
  {
    "id": 2,
    "full_name": "Daniel Reed",
    "email": "daniel@example.test",
    "street": "118 Oak Street",
    "city": "Springfield",
    "state": "IL",
    "zip": "62704",
    "active": false
  }
]
```

## Notes

- `resource` may contain one JSON object or a JSON array. Each object becomes one row, and each object key is used as a column name. A JSON array inserts multiple rows in one step.
- The step uses `INSERT IGNORE`, so a row that violates a unique key is skipped instead of failing the whole step. Make sure the table columns match the JSON keys.
- Replace the example unit names, file paths, table names and values with the ones from your project.
