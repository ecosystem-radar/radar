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

# kafka-read-offset

Read a Kafka message from a specific partition and offset.

## When to use

Use Kafka steps to create topics, publish messages and inspect messages in the Kafka facility of a ground.

## Step syntax

```text
Read message from Kafka topic '{topic: String}' partition '{partition: String}' offset '{offset: String}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `topic` | String | yes | Kafka topic name |
| `partition` | String | yes | Partition number |
| `offset` | String | yes | Message offset |

## Feature example

```text
import radar.core.kafka.read-offset@3.9.0X1.0

Feature: kafka-read-offset example

  Scenario: Use kafka-read-offset
    Given Read message from Kafka topic 'orders.created' partition '0' offset '0'
```

## Resource files

This step takes its values directly from the feature and does not need a resource file. Long values can live in `tests/resources` when the parameter accepts a path.

## Notes

- Kafka steps use the Kafka facility configured by the Kafka library; they do not take a connection parameter. Use the topic and key values from your own ground.
- Replace the example unit names, file paths, table names and values with the ones from your project.
