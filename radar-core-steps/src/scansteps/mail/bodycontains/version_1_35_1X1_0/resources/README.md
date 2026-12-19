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

# mail-body-contains

Assert that the body of the last matched email contains text.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `text` | yes | Expected text in the plain-text or HTML email body |

## Example

Use after `mail-wait-for-email`; the step checks the message selected by that wait step.

```text
import radar.core.mail.body-contains@1.35.1X1.0

Feature: Email checks

  Scenario: Check captured email
    Then Email body contains 'Your payment was received'
```
