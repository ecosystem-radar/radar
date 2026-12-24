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

package com.ecosystems.radar.step.scanstep.kafka.produce.version_3_9_0X1_0.service;

import com.ecosystems.radar.feature.model.StepExecutionResultData;import java.util.Map;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import com.ecosystems.radar.step.scanstep.kafka.produce.version_3_9_0X1_0.repository.KafkaProduceStepDefinitionRepository;
import com.ecosystems.radar.step.scanstep.kafka.produce.version_3_9_0X1_0.model.KafkaProduceStepDefinition;
import com.ecosystems.radar.step.model.ScanStep;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.model.ScanContext;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.stereotype.Service;

/** group: kafka, type: kafka. Publishes a resource file to a Kafka topic. */
@Service
public class KafkaProduceStepService implements ScanStep {

    private final KafkaProduceStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;

    private static final Pattern TOPIC = Pattern.compile("[A-Za-z0-9._-]+");

    private final TestStepResourcesRepository testStepsResourcesLoader;

    public KafkaProduceStepService(TestStepResourcesRepository resources, KafkaProduceStepDefinitionRepository definitionRepository,
                                   StepDefinitionYamlValuesService values) {
        this.testStepsResourcesLoader = resources;
        this.definitionRepository = definitionRepository;
        this.values = values;
    }

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String topic = context.parameters().get("topic");
        String resource = context.parameters().get("resource");
        if (!TOPIC.matcher(topic).matches()) {
            throw new TestFailureException("invalid Kafka topic: " + topic);
        }
        String message = testStepsResourcesLoader.readFile(resource);
        Object bootstrapValue = getStepDefinition().getFacilityProperties().get("bootstrap-servers");
        String bootstrap = bootstrapValue == null ? null : String.valueOf(bootstrapValue);
        if (bootstrap == null || bootstrap.isBlank()) {
            throw new TestFailureException("kafka facility has no bootstrap-servers");
        }

        Properties config = new Properties();
        config.put("bootstrap.servers", bootstrap);
        config.put("key.serializer", StringSerializer.class.getName());
        config.put("value.serializer", StringSerializer.class.getName());
        config.put("acks", "all");
        config.put("max.block.ms", Duration.ofSeconds(30).toMillis());

        try (KafkaProducer<String, String> producer = new KafkaProducer<>(config)) {
            producer.send(new ProducerRecord<>(topic, message)).get(30, TimeUnit.SECONDS);
            producer.flush();
        } catch (Exception e) {
            throw new TestFailureException("Kafka publish to " + topic + " failed: " + e.getMessage(), e);
        }
        context.headers().put("kafkaTopic", topic);
        context.headers().put("kafkaMessage", message);
        return StepExecutionResultData.success();
    }


    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new KafkaProduceStepDefinition(
                values.text(data, "name"),
                values.text(data, "type"),
                values.text(data, "group"),
                values.text(data, "description"),
                values.texts(data.get("stepDefinition")),
                values.parameters(data.get("parameters")),
                definitionRepository.loadFacility(),
                values.text(data, "package"),
                values.text(data, "version"));
    }
}
