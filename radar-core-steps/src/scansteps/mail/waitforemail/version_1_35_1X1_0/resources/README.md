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

# mail-wait-for-email

Wait for an email to arrive in the Mailpit mailbox.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `recipient` | yes | Email recipient address |
| `subject` | yes | Email subject |
| `seconds` | no | Optional wait duration, for example 10s or 3m. Defaults to 3m |
| `connection` | yes | Mailpit connection YAML under tests/resources |

## Example

```text
import radar.core.mail.wait-for-email@1.35.1X1.0

Feature: Email checks

  Scenario: Check captured email
    Given Wait for email to 'customer@example.test' with subject 'Payment received'
        using '/tests/resources/billing/mailpit.yaml'
```
