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

# kafka-list-topics

List the topics available on the Kafka broker.

## When to use

Use Kafka steps to create topics, publish messages and inspect messages in the Kafka facility of a ground.

## Step syntax

```text
List Kafka topics
```

## Parameters

This step has no parameters.

## Feature example

```text
import radar.core.kafka.list-topics@3.9.0X1.0

Feature: kafka-list-topics example

  Scenario: Use kafka-list-topics
    Given List Kafka topics
```

## Resource files

This step takes its values directly from the feature and does not need a resource file. Long values can live in `tests/resources` when the parameter accepts a path.

## Notes

- Kafka steps use the Kafka facility configured by the Kafka library; they do not take a connection parameter. Use the topic and key values from your own ground.
- Replace the example unit names, file paths, table names and values with the ones from your project.
