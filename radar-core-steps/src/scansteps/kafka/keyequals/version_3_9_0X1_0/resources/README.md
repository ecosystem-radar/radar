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

# kafka-key-equals

Assert the key of the last read Kafka message.

## When to use

Use this step to work with Kafka topics and messages in a ground.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `key` | yes | Expected Kafka key |

## Feature example

```text
import radar.core.kafka.key-equals@3.9.0X1.0

Feature: Example kafka step

  Scenario: Use the step
    Then Kafka message key equals 'lab:key'
```

Replace the example values with aliases or literals from your own project.

## Resource files

This step takes its values directly from the feature; it does not need a resource file. Long values can still live in `tests/resources` when the parameter accepts a path.
