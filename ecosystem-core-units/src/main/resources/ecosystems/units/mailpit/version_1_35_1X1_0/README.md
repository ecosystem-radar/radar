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

# mailpit

Mailpit SMTP capture server with a REST API for assertions.

## When to use

Use this unit to capture SMTP mail in a ground and inspect it through the Mailpit API.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |

## Ecosystem example

```json
{
  "name": "mailpit",
  "type": "mailpit",
  "version": "1.35.1X1.0"
}
```

## Resource files

### Test connection — `/tests/resources/radar/mail/mailpit-connection.yaml`

Mail steps use a connection YAML under `tests/resources`:

```yaml
url: http://mailpit:8025
```

SMTP clients send mail to host `mailpit` on port 1025.

## Notes

- SMTP listens on port 1025 and the Mailpit API listens on port 8025 inside the ground. The unit name is the hostname.
- Use the Python runtime or your own service to send an email to `mailpit:1025`, then check it with the mail-* steps.
- No `port` parameter is needed; both ports are fixed for the unit.
