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

# mail-clear

Clear all messages from a Mailpit mailbox.

## When to use

Use this step to inspect messages captured by the Mailpit unit. Pair it with a Python runtime step when the scenario needs to send an email.

## Step syntax

```text
Clear mailbox using '{connection: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `connection` | File | yes | Mailpit connection YAML under tests/resources |

## Feature example

```text
import radar.core.mail.clear@1.35.1X1.0

Feature: mail-clear example

  Aliases:
    connection: '/tests/resources/radar/mail/mailpit-connection.yaml'

  Scenario: Use mail-clear
    Given Clear mailbox using '$connection'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `connection` — `/tests/resources/radar/mail/mailpit-connection.yaml`

```yaml
url: http://mailpit:8025
```

## Notes

- Mailpit captures messages sent by a test service or Python runtime script. The connection URL must point at the Mailpit unit API.
- Replace the example unit names, file paths, table names and values with the ones from your project.
