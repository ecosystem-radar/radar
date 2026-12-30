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

# postgresql-query

Run a SQL query file against PostgreSQL and store the returned rows in the step body.

## When to use

Use this step to prepare or inspect a PostgreSQL database in a ground.

## Step syntax

```text
Make SQL query in database '{database: File}' table '{table: String}' from file '{resource: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `database` | File | yes | Path to a database connection YAML under tests/resources |
| `table` | String | yes | Table for human-readable context |
| `resource` | File | yes | SQL file under tests/resources |

## Feature example

```text
import radar.core.postgresql.query@12X1.0

Feature: postgresql-query example

  Aliases:
    db: '/tests/resources/radar/postgresql/customers-db.yaml'
    resource: '/tests/resources/radar/sql/customers.sql'

  Scenario: Use postgresql-query
    Given Make SQL query in database '$db' table 'customers' from file '$resource'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `database` — `/tests/resources/radar/postgresql/customers-db.yaml`

```yaml
url: jdbc:postgresql://postgres-db:5432/customers
username: radar
password: radar
```

### `resource` — `/tests/resources/radar/sql/customers.sql`

```sql
SELECT id, full_name, email, street, city, state, zip, active
FROM customers
WHERE state = 'IL'
ORDER BY id;
```

## Notes

- The SQL file is executed as a query. Its rows are written to the response body as JSON, so JSON assertion steps can check them.
- Replace the example unit names, file paths, table names and values with the ones from your project.
