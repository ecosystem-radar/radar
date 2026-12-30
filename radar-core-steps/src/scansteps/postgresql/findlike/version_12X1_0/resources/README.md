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

# postgresql-find-like

Assert that a PostgreSQL query matches a SQL LIKE pattern on a column.

## When to use

Use this step to prepare or inspect a PostgreSQL database in a ground.

## Step syntax

```text
Find any sql row in database '{database: File}' table '{table: String}' with field '{field: String}' like '{value: String}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `database` | File | yes | Path to a database connection YAML under tests/resources |
| `table` | String | yes | Source table name |
| `field` | String | yes | Column to compare |
| `value` | String | yes | SQL LIKE pattern |

## Feature example

```text
import radar.core.postgresql.find-like@12X1.0

Feature: postgresql-find-like example

  Aliases:
    db: '/tests/resources/radar/postgresql/customers-db.yaml'

  Scenario: Use postgresql-find-like
    Then Find any sql row in database '$db' table 'customers' with field 'email' like '%@example.test'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `database` — `/tests/resources/radar/postgresql/customers-db.yaml`

```yaml
url: jdbc:postgresql://postgres-db:5432/customers
username: radar
password: radar
```

## Notes

- The step succeeds when at least one matching row exists. Table and column names must match the database schema.
- Replace the example unit names, file paths, table names and values with the ones from your project.
