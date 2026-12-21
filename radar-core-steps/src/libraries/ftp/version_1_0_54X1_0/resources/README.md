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

# ftp

Shared FTP client support for the `ftp-*` steps. It connects to the `ftp-server`
unit using Apache Commons Net 3.13.0 and is compatible with Pure-FTPd 1.0.54.

## Connection file

FTP steps read a connection YAML from `/tests/resources`:

```yaml
host: radar-ftp
port: 2100
username: radar
password: radar
```

For anonymous access, omit the credentials and set `anonymous: true`:

```yaml
host: radar-ftp
port: 2100
anonymous: true
```

Fields:

| Field | Required | Meaning |
| --- | --- | --- |
| `host` | yes | FTP server hostname inside the ground |
| `port` | no | FTP control port (default 21; the `ftp-server` unit uses 2100) |
| `username` | no | FTP login; omit it for anonymous access |
| `password` | no | Password for `username` |
| `anonymous` | no | Force anonymous login; an omitted username also means anonymous |
| `passive` | no | Use PASSIVE mode (default true) |
| `timeoutSeconds` | no | Connect and data timeout (default 10) |

The server and all its users share one FTP root. Seeded files and files uploaded by
one account are visible to the others.
