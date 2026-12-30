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

# mysql-read-8.4

Read a row from a MySQL table and assert a field value.

## When to use

Use this step to prepare or inspect a MySQL database in a ground.

## Step syntax

```text
Find any sql row in database '{database: File}' table '{table: String}' with field '{field: String}' equals '{value: String}' using MySQL 8.4
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `database` | File | yes | Path to a database connection YAML under tests/resources |
| `table` | String | yes | Source table name |
| `field` | String | yes | Column to compare |
| `value` | String | yes | Expected column value |

## Feature example

```text
import radar.core.mysql.read@8.4X1.0

Feature: mysql-read-8.4 example

  Aliases:
    db: '/tests/resources/radar/mysql/customers-db.yaml'

  Scenario: Use mysql-read-8.4
    Then Find any sql row in database '$db' table 'customers' with field 'email' equals 'alice@example.test' using MySQL 8.4
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `database` — `/tests/resources/radar/mysql/customers-db.yaml`

```yaml
url: jdbc:mysql://mysql-db:3306/customers?useSSL=false&allowPublicKeyRetrieval=true
username: radar
password: radar
```

## Notes

- The step succeeds when at least one matching row exists. Table and column names must match the database schema.
- Replace the example unit names, file paths, table names and values with the ones from your project.
