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

# s3-read-object

Downloads the object as UTF-8 text into the step body. Existing JSON and XML steps can inspect the content.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `key` | yes | S3 object key |
| `bucket` | yes | S3 bucket name |
| `connection` | yes | S3 connection YAML under tests/resources |

## Feature example

```text
import radar.core.s3.read-object@4.59X1.0
import radar.core.json.path-equals@1.0.0X1.0

Feature: S3 read

  Scenario: Read and analyze an object
    Given Read S3 object 'public/seed.json' in bucket 'radar' using '$s3'
    Then Response body is JSON and has field 'value' equal to 'seed'
```
