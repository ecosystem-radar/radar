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

# mail-count-equals

Assert the exact number of emails sent to a recipient.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `count` | yes | Expected number of emails |
| `recipient` | yes | Email recipient address |
| `connection` | yes | Mailpit connection YAML under tests/resources |

## Example

```text
import radar.core.mail.count-equals@1.35.1X1.0

Feature: Email checks

  Scenario: Check captured email
    Then Mailbox contains '1' email to 'customer@example.test'
        using '/tests/resources/billing/mailpit.yaml'
```
