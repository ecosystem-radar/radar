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

# mongodb

MongoDB unit with a database selected per unit.

## When to use

Use this unit when a scenario needs a MongoDB database for documents, filters and assertions.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |
| `port` | no | Optional MongoDB port. Defaults to 27017. |
| `database` | no | Optional database name. Defaults to radar. |

## Ecosystem example

```json
{
  "name": "mongodb",
  "type": "mongodb",
  "version": "7X1.0",
  "database": "radar"
}
```

## Resource files

### Test connection — `/tests/resources/radar/mongodb/mongodb-connection.yaml`

MongoDB steps use a connection YAML under `tests/resources`:

```yaml
host: mongodb
port: 27017
database: radar
```

## Notes

- MongoDB listens on port 27017 inside the ground. The unit name is the hostname.
- `database` defaults to `radar` when omitted.
- The test connection must use the same host, port and database as the unit in your ecosystem.
