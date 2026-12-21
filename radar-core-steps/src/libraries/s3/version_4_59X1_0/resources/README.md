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

# s3

Shared S3 client support for the `s3-*` steps. It uses AWS SDK for Java v2
(Apache-2.0) with path-style access and is compatible with the SeaweedFS 4.59
`s3-server` unit.

## Connection file

S3 steps read a connection YAML from `/tests/resources`:

```yaml
endpoint: http://radar-s3:8333
region: us-east-1
accessKey: radar
secretKey: radar
```

Fields:

| Field | Required | Meaning |
| --- | --- | --- |
| `endpoint` | yes | S3 endpoint inside the ground, including `http://` or `https://` |
| `region` | no | AWS signing region (default `us-east-1`) |
| `accessKey` | yes | S3 access key |
| `secretKey` | yes | S3 secret key |
| `timeoutSeconds` | no | Client API timeout (default 30) |

Object keys and bucket names use the standard S3 path-style form. A leading
slash on an object key is ignored.
