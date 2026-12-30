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

# s3-server

SeaweedFS 4.59 S3-compatible object storage with static credentials and optional seed objects.

## When to use

Use this unit when a scenario needs an S3-compatible object store with seeded buckets and objects.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |
| `accessKey` | yes | S3 access key used by tests and by the unit's internal init. |
| `secretKey` | yes | S3 secret key paired with accessKey. |
| `buckets` | no | Optional buckets created on startup. Buckets referenced by files are added automatically. |
| `files` | no | Seed objects copied into buckets. Each item has resource, bucket and key. |

## Ecosystem example

```json
{
  "name": "s3-server",
  "type": "s3-server",
  "version": "4.59X1.0",
  "accessKey": "radar",
  "secretKey": "radar",
  "buckets": ["radar"],
  "files": [
    {
      "resource": "/ecosystems/resources/s3/customers.json",
      "bucket": "radar",
      "key": "/exports/customers.json"
    }
  ]
}
```

## Resource files

### Seed object — `/ecosystems/resources/s3/customers.json`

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

## Notes

- S3 listens on port 8333 inside the ground. The unit name is the hostname used in the endpoint URL.
- `accessKey` and `secretKey` must match the S3 connection YAML used by the S3 steps.
- Buckets referenced by `files` are created automatically if they are not listed in `buckets`.
