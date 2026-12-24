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

# s3-list-objects

Lists object keys as a JSON array, sorted lexicographically, in the step body. Use the optional prefix to narrow the listing. JSON steps can inspect the array.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `bucket` | yes | S3 bucket name |
| `prefix` | no | Optional object key prefix |
| `connection` | yes | S3 connection YAML under tests/resources |

## Feature example

```text
import radar.core.s3.list-objects@4.59X1.0

Feature: S3 listing

  Scenario: List objects
    Given Get S3 object list from bucket 'radar' with prefix 'public' using '$s3'
    Then Response body is JSON and equals resource '$public-list'
```
