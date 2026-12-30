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

## When to use

Use this step to inspect messages captured by the Mailpit unit. Pair it with a Python runtime step when the scenario needs to send an email.

## Step syntax

```text
Email body contains '{text: String}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `text` | String | yes | Expected text in the plain-text or HTML email body |

## Feature example

```text
import radar.core.mail.body-contains@1.35.1X1.0

Feature: mail-body-contains example

  Scenario: Use mail-body-contains
    Then Email body contains 'Order confirmed'
```

## Resource files

This step takes its values directly from the feature and does not need a resource file. Long values can live in `tests/resources` when the parameter accepts a path.

## Notes

- Mailpit captures messages sent by a test service or Python runtime script. The connection URL must point at the Mailpit unit API.
- Replace the example unit names, file paths, table names and values with the ones from your project.
