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

Poll an FTP path until the file exists or the timeout expires. The step does not
change the step body; follow it with `ftp-read-file` to check the content.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `remote` | yes | Remote FTP path |
| `seconds` | no | Optional wait duration, for example `10s` or `3m`. Defaults to `3m` |
| `connection` | yes | FTP connection YAML under tests/resources |

## Example

```text
import radar.core.ftp.wait-for-file@1.0.54X1.0
import radar.core.ftp.read-file@1.0.54X1.0
import radar.core.json.path-equals@1.0.0X1.0

Feature: Wait for a file

  Scenario: Wait and inspect content
    Given Wait up to 10 seconds for FTP file '/lab/hello.json' using '$ftp'
    When Read FTP file '/lab/hello.json' using '$ftp'
    Then Response body is JSON and has field 'status' equal to 'ready'
```
