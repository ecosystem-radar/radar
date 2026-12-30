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

# kafka-produce

Publish the content of a resource file to a Kafka topic.

## When to use

Use Kafka steps to create topics, publish messages and inspect messages in the Kafka facility of a ground.

## Step syntax

```text
Publish message to Kafka topic '{topic: String}' from resource '{resource: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `topic` | String | yes | Kafka topic name |
| `resource` | File | yes | Message file under tests/resources |

## Feature example

```text
import radar.core.kafka.produce@3.9.0X1.0

Feature: kafka-produce example

  Aliases:
    resource: '/tests/resources/radar/kafka/order-created.json'

  Scenario: Use kafka-produce
    Given Publish message to Kafka topic 'orders.created' from resource '$resource'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `resource` — `/tests/resources/radar/kafka/order-created.json`

```json
{
  "event": "order.created",
  "orderId": "ORD-1001",
  "customer": "alice@example.test"
}
```

## Notes

- Kafka steps use the Kafka facility configured by the Kafka library; they do not take a connection parameter. Use the topic and key values from your own ground.
- Replace the example unit names, file paths, table names and values with the ones from your project.
