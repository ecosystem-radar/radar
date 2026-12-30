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

# postgresql-clean

Truncate all public tables in a PostgreSQL database.

## When to use

Use this step to prepare or inspect a PostgreSQL database in a ground.

## Step syntax

```text
Clean all sql tables in database '{database: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `database` | File | yes | Path to a database connection YAML under tests/resources |

## Feature example

```text
import radar.core.postgresql.clean@12X1.0

Feature: postgresql-clean example

  Aliases:
    db: '/tests/resources/radar/postgresql/customers-db.yaml'

  Scenario: Use postgresql-clean
    Given Clean all sql tables in database '$db'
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

- This truncates all tables in the configured database. It is usually used in `Before every feature:` to give each scenario a clean state.
- Replace the example unit names, file paths, table names and values with the ones from your project.
