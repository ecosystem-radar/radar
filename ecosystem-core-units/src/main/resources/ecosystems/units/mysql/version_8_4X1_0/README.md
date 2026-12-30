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

# mysql-database

MySQL 8.4 facility used as a unit database.

## When to use

Use this unit when a scenario needs a MySQL database for SQL steps and database-backed assertions.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |
| `database` | yes | Database name. |
| `username` | yes | Database user. |
| `password` | yes | Database password. |
| `port` | no | Optional database port. Defaults to 3306. Internal to the ground, not published to the host. |

## Ecosystem example

```json
{
  "name": "mysql-db",
  "type": "mysql-database",
  "version": "8.4X1.0",
  "database": "customers",
  "username": "radar",
  "password": "radar"
}
```

## Resource files

### Test connection — `/tests/resources/radar/mysql/customers-db.yaml`

SQL steps use a JDBC connection YAML under `tests/resources`:

```yaml
url: jdbc:mysql://mysql-db:3306/customers?useSSL=false&allowPublicKeyRetrieval=true
username: radar
password: radar
```

## Notes

- MySQL listens on port 3306 inside the ground. The unit name is the hostname used in the JDBC URL.
- `database`, `username` and `password` configure the initial database and credentials.
- Leave `port` unset unless a specific internal port is required. The database is available only on the ground network.
