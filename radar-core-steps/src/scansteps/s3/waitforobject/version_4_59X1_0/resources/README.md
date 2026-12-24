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

# s3-wait-for-object

Polls S3 HEAD for the object every 250 ms. The step does not change the step body; follow it with `s3-read-object` to check the content.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `key` | yes | S3 object key |
| `bucket` | yes | S3 bucket name |
| `seconds` | no | Timeout in seconds; defaults to 3m when omitted from the step text |
| `connection` | yes | S3 connection YAML under tests/resources |

## Feature example

```text
import radar.core.s3.wait-for-object@4.59X1.0
import radar.core.s3.read-object@4.59X1.0

Feature: S3 wait

  Scenario: Wait and inspect content
    Given Wait up to 10 seconds for S3 object 'lab/hello.json' in bucket 'radar' using '$s3'
    When Read S3 object 'lab/hello.json' in bucket 'radar' using '$s3'
    Then Response body is JSON and has field 'status' equal to 'ready'
```
