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

Replaces an existing file through its FTP path. Fails if the file does not already exist.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `remote` | yes | Existing remote FTP path |
| `resource` | yes | Resource under tests/resources |
| `connection` | yes | FTP connection YAML under tests/resources |


## Feature example

```text
import radar.core.ftp.update-file@1.0.54X1.0

Feature: FTP update

  Scenario: Update a file
    Given Update FTP file '/lab/hello.json' from '$updated' using '$ftp'
```

## Connection

The `connection` parameter points to a YAML file under `/tests/resources`. See the FTP
library notes in the Radar repository for all fields; the unit uses port 2100.
