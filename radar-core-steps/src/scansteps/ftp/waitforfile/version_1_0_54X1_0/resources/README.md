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

# ftp-wait-for-file

Poll until an FTP file exists or the timeout expires.

## When to use

Use these steps to prepare or inspect files on the ftp-server unit in a ground.

## Step syntax

```text
Wait up to {seconds: String} seconds for FTP file '{remote: String}' using '{connection: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `remote` | String | yes | Remote FTP path |
| `seconds` | String | no | Timeout in seconds |
| `connection` | File | yes | FTP connection YAML under tests/resources |

## Feature example

```text
import radar.core.ftp.wait-for-file@1.0.54X1.0

Feature: ftp-wait-for-file example

  Aliases:
    connection: '/tests/resources/radar/ftp/ftp-connection.yaml'

  Scenario: Use ftp-wait-for-file
    Given Wait up to 10 seconds for FTP file '/public/customers.json' using '$connection'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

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
