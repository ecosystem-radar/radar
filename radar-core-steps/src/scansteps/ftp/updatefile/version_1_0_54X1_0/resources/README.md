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

# ftp-update-file

Replace an existing FTP file with the content of a test resource.

## When to use

Use these steps to prepare or inspect files on the ftp-server unit in a ground.

## Step syntax

```text
Update FTP file '{remote: String}' from '{resource: File}' using '{connection: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `remote` | String | yes | Existing remote FTP path |
| `resource` | File | yes | Resource under tests/resources |
| `connection` | File | yes | FTP connection YAML under tests/resources |

## Feature example

```text
import radar.core.ftp.update-file@1.0.54X1.0

Feature: ftp-update-file example

  Aliases:
    resource: '/tests/resources/radar/ftp/customers.json'
    connection: '/tests/resources/radar/ftp/ftp-connection.yaml'

  Scenario: Use ftp-update-file
    Given Update FTP file '/public/customers.json' from '$resource' using '$connection'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `resource` — `/tests/resources/radar/ftp/customers.json`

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

### `connection` — `/tests/resources/radar/ftp/ftp-connection.yaml`

```yaml
host: ftp-server
port: 2100
username: radar
password: radar
passive: true
```

## Notes

- FTP steps connect to the ftp-server unit using the connection YAML. The host and port must match the unit name and port in your ecosystem.
- Replace the example unit names, file paths, table names and values with the ones from your project.
