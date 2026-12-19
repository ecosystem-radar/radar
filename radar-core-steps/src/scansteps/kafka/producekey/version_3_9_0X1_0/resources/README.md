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

# kafka-produce-with-key

Publish a resource file to a Kafka topic with a key.

## When to use

Use this step to work with Kafka topics and messages in a ground.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `topic` | yes | Kafka topic name |
| `key` | yes | Kafka message key |
| `resource` | yes | Message file under tests/resources |

## Feature example

```text
import radar.core.kafka.produce-with-key@3.9.0X1.0

Feature: Example kafka step

  Scenario: Use the step
    Given Publish message to Kafka topic 'incoming-billings.json' with key 'lab:key' from resource 'radar/kafka/message.json'
```

Replace the example values with aliases or literals from your own project.

## Resource files

Resource paths are relative to `tests/resources` and are usually passed through feature aliases.

### `resource`

A JSON message file:

```json
{"name": "Jessica"}
```

