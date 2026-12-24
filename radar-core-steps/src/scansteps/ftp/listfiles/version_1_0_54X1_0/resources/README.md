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

# ftp-list-files

Lists regular files in the selected directory as a JSON array of file names, sorted alphabetically. The array is stored in the step body, so JSON steps can assert on it. Directories, `.` and `..` are omitted.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `path` | no | Optional remote FTP directory; defaults to the root |
| `connection` | yes | FTP connection YAML under tests/resources |


## Feature example

```text
import radar.core.ftp.list-files@1.0.54X1.0

Feature: FTP listing

  Scenario: List files
    When Get FTP file list from '/public' using '$ftp'
    Then Response body is JSON and has '1' items
```

## Connection

The `connection` parameter points to a YAML file under `/tests/resources`. See the FTP
library notes in the Radar repository for all fields; the unit uses port 2100.
