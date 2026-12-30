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

Replace an existing S3 object with the content of a test resource.

## When to use

Use this step to prepare or inspect objects in the S3-compatible storage unit in a ground.

## Step syntax

```text
Update S3 object '{key: String}' in bucket '{bucket: String}' from '{resource: File}' using '{connection: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `key` | String | yes | Existing S3 object key |
| `bucket` | String | yes | S3 bucket name |
| `resource` | File | yes | Resource under tests/resources |
| `connection` | File | yes | S3 connection YAML under tests/resources |

## Feature example

```text
import radar.core.s3.update-object@4.59X1.0

Feature: s3-update-object example

  Aliases:
    resource: '/tests/resources/radar/s3/customers.json'
    connection: '/tests/resources/radar/s3/s3-connection.yaml'

  Scenario: Use s3-update-object
    Given Update S3 object 'exports/customers.json' in bucket 'radar' from '$resource' using '$connection'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `resource` — `/tests/resources/radar/s3/customers.json`

```json
[
  {
    "id": 1,
    "full_name": "Alice Morgan",
    "email": "alice@example.test",
    "street": "742 Maple Avenue",
    "city": "Springfield",
    "state": "IL",
    "zip": "62704",
    "active": true
  },
  {
    "id": 2,
    "full_name": "Daniel Reed",
    "email": "daniel@example.test",
    "street": "118 Oak Street",
    "city": "Springfield",
    "state": "IL",
    "zip": "62704",
    "active": false
  }
]
```

### `connection` — `/tests/resources/radar/s3/s3-connection.yaml`

```yaml
endpoint: http://s3-server:8333
region: us-east-1
accessKey: radar
secretKey: radar
timeoutSeconds: 15
```

## Notes

- S3 steps use path-style access against the endpoint in the connection YAML. The access key and secret must match the s3-server unit.
- Replace the example unit names, file paths, table names and values with the ones from your project.
