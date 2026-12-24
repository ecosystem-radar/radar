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

# ftp-read-file

Downloads the file as UTF-8 text into the step body. Existing JSON and XML steps can inspect the result; for example `json-path-equals` or `xml-path-equals`.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `remote` | yes | Remote FTP path |
| `connection` | yes | FTP connection YAML under tests/resources |


## Feature example

```text
import radar.core.ftp.read-file@1.0.54X1.0
import radar.core.json.path-equals@1.0.0X1.0

Feature: FTP read

  Scenario: Read and analyze a file
    Given Read FTP file '/public/seed.json' using '$ftp'
    Then Response body is JSON and has field 'value' equal to 'seed'
```

## Connection

The `connection` parameter points to a YAML file under `/tests/resources`. See the FTP
library notes in the Radar repository for all fields; the unit uses port 2100.
