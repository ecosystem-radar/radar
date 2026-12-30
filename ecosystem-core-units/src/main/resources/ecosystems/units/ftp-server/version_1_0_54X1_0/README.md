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

# ftp-server

Pure-FTPd 1.0.54 FTP server with seeded files, credentials and optional anonymous access.

## When to use

Use this unit when a scenario needs an FTP server with seeded files, authenticated access or anonymous read/write access.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |
| `username` | no | Optional FTP login. Requires password. |
| `password` | no | Password for username. Required when username is set. |
| `anonymous` | no | Enable anonymous FTP access. Defaults to true when username is omitted, otherwise false. |
| `files` | no | Files copied to the shared FTP root. Each item has resource and path. |

## Ecosystem example

```json
{
  "name": "ftp",
  "type": "ftp-server",
  "version": "1.0.54X1.0",
  "username": "radar",
  "password": "radar",
  "anonymous": true,
  "files": [
    {
      "resource": "/ecosystems/resources/ftp/customers.json",
      "path": "/public/customers.json"
    }
  ]
}
```

## Resource files

### Seeded file — `/ecosystems/resources/ftp/customers.json`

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

- FTP listens on port 2100 inside the ground. The unit name is also the FTP hostname.
- Omit `username` and `password` to use anonymous access. `anonymous` defaults to true without a username and false when credentials are supplied.
- Files in `files` are copied under the shared FTP root before the unit starts. Tests use a FTP connection YAML to reach this unit.
