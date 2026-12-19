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

# kafka-poll

Poll a Kafka topic for a message for a bounded duration.

## When to use

Use this step to work with Kafka topics and messages in a ground.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `topic` | yes | Kafka topic name |
| `duration` | yes | Wait duration, for example 20s or 1m |

## Feature example

```text
import radar.core.kafka.poll@3.9.0X1.0

Feature: Example kafka step

  Scenario: Use the step
    Given Poll Kafka topic 'incoming-billings.json' for 'sample-duration' waiting for message
```

Replace the example values with aliases or literals from your own project.

## Resource files

This step takes its values directly from the feature; it does not need a resource file. Long values can still live in `tests/resources` when the parameter accepts a path.
