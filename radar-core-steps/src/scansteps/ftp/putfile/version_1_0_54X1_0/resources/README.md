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

# ftp-put-file

Uploads a text resource from `tests/resources` to the server. Parent directories are created when needed and an existing file is overwritten.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `resource` | yes | Resource under tests/resources |
| `remote` | yes | Remote FTP path |
| `connection` | yes | FTP connection YAML under tests/resources |


## Feature example

```text
import radar.core.ftp.put-file@1.0.54X1.0

Feature: FTP upload

  Scenario: Put a file
    Given Put FTP file '$upload' at '/lab/hello.json' using '$ftp'
```

## Connection

The `connection` parameter points to a YAML file under `/tests/resources`. See the FTP
library notes in the Radar repository for all fields; the unit uses port 2100.
