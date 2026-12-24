/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.ecosystems.radar.library.kafka;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.TopicExistsException;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class KafkaActions {

    private final KafkaSupport support;
    private final TestStepResourcesRepository resources;

    public void create(ScanContext context) {
        String topic = context.parameters().get("topic");
        support.validateTopic(topic);
        int partitions = integer(context.parameters().get("partitions"), "partitions");
        try (AdminClient admin = AdminClient.create(support.adminProperties())) {
            admin.createTopics(List.of(new NewTopic(topic, partitions, (short) 1)))
                    .all().get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            Throwable cause = e instanceof ExecutionException && e.getCause() != null ? e.getCause() : e;
            if (!(cause instanceof TopicExistsException)) {
                throw new TestFailureException("cannot create Kafka topic " + topic + ": " + cause(cause), cause);
            }
        }
    }

    public void delete(ScanContext context) {
        String topic = context.parameters().get("topic");
        support.validateTopic(topic);
        try (AdminClient admin = AdminClient.create(support.adminProperties())) {
            admin.deleteTopics(List.of(topic)).all().get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new TestFailureException("cannot delete Kafka topic " + topic + ": " + cause(e), e);
        }
    }

    public void list(ScanContext context) {
        try (AdminClient admin = AdminClient.create(support.adminProperties())) {
            List<String> topics = List.copyOf(admin.listTopics().names().get(30, TimeUnit.SECONDS));
            context.headers().put("kafkaTopics", topics);
        } catch (Exception e) {
            throw new TestFailureException("cannot list Kafka topics: " + cause(e), e);
        }
    }

    public void produceKey(ScanContext context) {
        String topic = context.parameters().get("topic");
        String key = context.parameters().get("key");
        support.validateTopic(topic);
        String message = resources.readFile(context.parameters().get("resource"));
        var props = new java.util.Properties();
        props.put("bootstrap.servers", support.bootstrap());
        props.put("key.serializer", StringSerializer.class.getName());
        props.put("value.serializer", StringSerializer.class.getName());
        props.put("acks", "all");
        props.put("max.block.ms", "30000");
        try (KafkaProducer<String, String> producer = new KafkaProducer<>(props)) {
            producer.send(new ProducerRecord<>(topic, key, message)).get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new TestFailureException("Kafka publish to " + topic + " failed: " + cause(e), e);
        }
        context.headers().put("kafkaKey", key);
        context.headers().put("kafkaMessage", message);
    }

    public StepExecutionResultData readFirst(ScanContext context) {
        return readInto(context, context.parameters().get("topic"), null, null, true, false);
    }

    public StepExecutionResultData readLast(ScanContext context) {
        return readInto(context, context.parameters().get("topic"), null, null, false, true);
    }

    public StepExecutionResultData readOffset(ScanContext context) {
        String topic = context.parameters().get("topic");
        int partition = integer(context.parameters().get("partition"), "partition");
        long offset = longValue(context.parameters().get("offset"), "offset");
        return readInto(context, topic, partition, offset, false, false);
    }

    public StepExecutionResultData poll(ScanContext context) {
        String topic = context.parameters().get("topic");
        support.validateTopic(topic);
        String durationText = context.parameters().get("duration");
        Duration timeout = KafkaSupport.duration(durationText);
        if (timeout == null) {
            return StepExecutionResultData.failure("invalid Kafka duration: " + durationText,
                    KafkaAttachments.state("topic", topic, "duration", durationText));
        }
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(support.consumerProperties("radar-poll-" + UUID.randomUUID()))) {
            consumer.subscribe(List.of(topic));
            ConsumerRecord<String, String> record = pollUntil(consumer, timeout);
            if (record == null) {
                return StepExecutionResultData.failure("timed out after " + timeout.toSeconds()
                        + "s waiting for a Kafka message on " + topic,
                        KafkaAttachments.state("topic", topic, "duration", durationText));
            }
            store(context, record);
            return StepExecutionResultData.success();
        }
    }

    public StepExecutionResultData keyEquals(ScanContext context) {
        Object actual = context.headers().get("kafkaKey");
        String expected = context.parameters().get("key");
        if (actual == null || !String.valueOf(actual).equals(expected)) {
            return failure(context, "expected Kafka key \"" + expected + "\" but was " + actual);
        }
        return StepExecutionResultData.success();
    }

    public StepExecutionResultData valueEquals(ScanContext context) {
        String actual = String.valueOf(context.body() == null ? "" : context.body());
        String expected = context.parameters().get("value");
        if (!actual.equals(expected)) {
            return failure(context, "expected Kafka value \"" + expected + "\" but was \"" + actual + "\"");
        }
        return StepExecutionResultData.success();
    }

    public StepExecutionResultData valueResource(ScanContext context) {
        String expected = resources.readFile(context.parameters().get("resource"));
        String actual = String.valueOf(context.body() == null ? "" : context.body());
        if (!actual.equals(expected)) {
            return failure(context, "Kafka value does not equal resource '" + context.parameters().get("resource") + "'");
        }
        return StepExecutionResultData.success();
    }

    private StepExecutionResultData failure(ScanContext context, String message) {
        return StepExecutionResultData.failure(message, KafkaAttachments.from(context));
    }

    private StepExecutionResultData readInto(ScanContext context, String topic, Integer partition, Long offset,
                                             boolean first, boolean last) {
        support.validateTopic(topic);
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(support.consumerProperties("radar-read-" + UUID.randomUUID()))) {
            List<TopicPartition> partitions = consumer.partitionsFor(topic).stream()
                    .map(info -> new TopicPartition(info.topic(), info.partition()))
                    .toList();
            if (partitions.isEmpty()) {
                return StepExecutionResultData.failure("Kafka topic has no partitions: " + topic,
                        KafkaAttachments.state("topic", topic, "partition", partition, "offset", offset));
            }
            if (partition != null) {
                TopicPartition selected = new TopicPartition(topic, partition);
                consumer.assign(List.of(selected));
                consumer.seek(selected, offset == null ? 0 : offset);
            } else if (last) {
                var ends = consumer.endOffsets(partitions);
                TopicPartition selected = partitions.stream()
                        .filter(tp -> ends.getOrDefault(tp, 0L) > 0)
                        .findFirst()
                        .orElse(null);
                if (selected == null) {
                    return StepExecutionResultData.failure("Kafka topic is empty: " + topic,
                            KafkaAttachments.state("topic", topic, "partition", partition, "offset", offset));
                }
                consumer.assign(List.of(selected));
                consumer.seek(selected, ends.get(selected) - 1);
            } else {
                consumer.assign(partitions);
                if (first) consumer.seekToBeginning(partitions);
            }
            ConsumerRecord<String, String> record = pollUntil(consumer, Duration.ofSeconds(10));
            if (record == null) {
                return StepExecutionResultData.failure("no Kafka message found on " + topic,
                        KafkaAttachments.state("topic", topic, "partition", partition, "offset", offset));
            }
            store(context, record);
            return StepExecutionResultData.success();
        }
    }

    private ConsumerRecord<String, String> pollUntil(KafkaConsumer<String, String> consumer, Duration timeout) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(250));
            if (!records.isEmpty()) return records.iterator().next();
        }
        return null;
    }

    private void store(ScanContext context, ConsumerRecord<String, String> record) {
        context.setBody(record.value());
        context.headers().put("kafkaTopic", record.topic());
        context.headers().put("kafkaKey", record.key());
        context.headers().put("kafkaPartition", record.partition());
        context.headers().put("kafkaOffset", record.offset());
    }

    private static int integer(String value, String name) {
        try { return Integer.parseInt(value); }
        catch (Exception e) { throw new TestFailureException("invalid Kafka " + name + ": " + value, e); }
    }

    private static long longValue(String value, String name) {
        try { return Long.parseLong(value); }
        catch (Exception e) { throw new TestFailureException("invalid Kafka " + name + ": " + value, e); }
    }

    private static String cause(Exception e) {
        Throwable cause = e instanceof ExecutionException && e.getCause() != null ? e.getCause() : e;
        return cause(cause);
    }

    private static String cause(Throwable cause) {
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
