# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

import radar.core.json.equals-resource@1.0.0
import radar.core.kafka.create-topic@1.0.0
import radar.core.kafka.delete-topic@1.0.0
import radar.core.kafka.key-equals@1.0.0
import radar.core.kafka.list-topics@1.0.0
import radar.core.kafka.poll@1.0.0
import radar.core.kafka.produce-with-key@1.0.0
import radar.core.kafka.read-first@1.0.0
import radar.core.kafka.read-last@1.0.0
import radar.core.kafka.read-offset@1.0.0

Feature: Kafka broker
  Verify Kafka topic, message and polling steps against the self-testing broker.

  Aliases:
    message: 'radar/kafka/message.json'

  Scenario: Create publish poll and delete a keyed topic
    Given Create Kafka topic 'radar-kafka-basic' with '1' partitions
    Given Publish message to Kafka topic 'radar-kafka-basic'
          with key 'user-1' from resource '$message'
    When Poll Kafka topic 'radar-kafka-basic' for '20s' waiting for message
    Then Kafka message key equals 'user-1'
    Then Response body equals resource '$message'
    Then Delete Kafka topic 'radar-kafka-basic'

  Scenario: Read first last and specific offset
    Given Create Kafka topic 'radar-kafka-read' with '1' partitions
    Given Publish message to Kafka topic 'radar-kafka-read'
          with key 'first' from resource '$message'
    And Publish message to Kafka topic 'radar-kafka-read'
          with key 'last' from resource '$message'
    When Read first message from Kafka topic 'radar-kafka-read'
    Then Kafka message key equals 'first'
    When Read last message from Kafka topic 'radar-kafka-read'
    Then Kafka message key equals 'last'
    When Read message from Kafka topic 'radar-kafka-read' partition '0' offset '0'
    Then Kafka message key equals 'first'
    Then Delete Kafka topic 'radar-kafka-read'

  Scenario: List Kafka topics
    When List Kafka topics
