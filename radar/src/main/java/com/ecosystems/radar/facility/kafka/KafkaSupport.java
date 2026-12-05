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

package com.ecosystems.radar.facility.kafka;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.repository.StepDefinitionYamlRepository;
import java.time.Duration;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class KafkaSupport {

    private static final Pattern TOPIC = Pattern.compile("[A-Za-z0-9._-]+");
    private final StepDefinitionYamlRepository yaml;

    public String bootstrap() {
        Map<String, Object> facility = yaml.loadFacility("kafka/produce/version_1_0_0");
        Object value = facility.get("bootstrap-servers");
        if (value == null || String.valueOf(value).isBlank()) {
            throw new TestFailureException("kafka facility has no bootstrap-servers");
        }
        return String.valueOf(value);
    }

    public void validateTopic(String topic) {
        if (topic == null || !TOPIC.matcher(topic).matches()) {
            throw new TestFailureException("invalid Kafka topic: " + topic);
        }
    }

    public Properties consumerProperties(String group) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, group);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");
        return props;
    }

    public Properties adminProperties() {
        Properties props = new Properties();
        props.put("bootstrap.servers", bootstrap());
        return props;
    }

    public static Duration duration(String value) {
        String text = value == null ? "" : value.trim().toLowerCase();
        if (text.matches("\\d+")) {
            return Duration.ofSeconds(Long.parseLong(text));
        }
        if (text.matches("\\d+s")) {
            return Duration.ofSeconds(Long.parseLong(text.substring(0, text.length() - 1)));
        }
        if (text.matches("\\d+m")) {
            return Duration.ofMinutes(Long.parseLong(text.substring(0, text.length() - 1)));
        }
        try {
            return Duration.parse(text);
        } catch (Exception e) {
            throw new TestFailureException("invalid duration: " + value);
        }
    }
}
