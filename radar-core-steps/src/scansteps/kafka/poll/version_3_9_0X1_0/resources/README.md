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

Use Kafka steps to create topics, publish messages and inspect messages in the Kafka facility of a ground.

## Step syntax

```text
Poll Kafka topic '{topic: String}' for '{duration: String}' waiting for message
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `topic` | String | yes | Kafka topic name |
| `duration` | String | yes | Wait duration, for example 20s or 1m |

## Feature example

```text
import radar.core.kafka.poll@3.9.0X1.0

Feature: kafka-poll example

  Scenario: Use kafka-poll
    Given Poll Kafka topic 'orders.created' for '20s' waiting for message
```

## Resource files

This step takes its values directly from the feature and does not need a resource file. Long values can live in `tests/resources` when the parameter accepts a path.

## Notes

- Kafka steps use the Kafka facility configured by the Kafka library; they do not take a connection parameter. Use the topic and key values from your own ground.
- Replace the example unit names, file paths, table names and values with the ones from your project.
