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

# s3-update-object

Replaces an existing object. Fails if the object does not already exist.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `key` | yes | Existing S3 object key |
| `bucket` | yes | S3 bucket name |
| `resource` | yes | Resource under tests/resources |
| `connection` | yes | S3 connection YAML under tests/resources |

## Feature example

```text
import radar.core.s3.update-object@4.59X1.0

Feature: S3 update

  Scenario: Update an object
    Given Update S3 object 'lab/hello.json' in bucket 'radar' from '$updated' using '$s3'
```
