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

# kafka

Single-node KRaft Kafka facility for async scenarios.

## When to use

Use this unit for asynchronous scenarios that need a single-node Kafka broker and topic/message checks.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |
| `port` | no | Optional broker port. Defaults to 9092. Internal to the ground, not published to the host. |

## Ecosystem example

```json
{
  "name": "kafka",
  "type": "kafka",
  "version": "3.9.0X1.0"
}
```

## Notes

- Kafka listens on port 9092 inside the ground. The unit name is the broker hostname.
- Kafka steps use the Kafka facility and do not require a connection resource. The library default bootstrap server is `kafka:9092`.
- The broker uses a single-node KRaft setup. Leave `port` unset unless you need a specific internal port.
