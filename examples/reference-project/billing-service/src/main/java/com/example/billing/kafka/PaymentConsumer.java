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

package com.example.billing.kafka;

import com.example.billing.event.PaymentEvent;
import com.example.billing.service.BillingService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Reads payment events from Kafka.
 *
 * The listener receives the raw JSON string and converts it to a
 * {@link PaymentEvent} explicitly. Keeping the value deserializer as a string
 * makes the example easy to follow and keeps the Kafka configuration small.
 */
@Component
public class PaymentConsumer {

    private final ObjectMapper json;
    private final BillingService billing;

    public PaymentConsumer(ObjectMapper json, BillingService billing) {
        this.json = json;
        this.billing = billing;
    }

    @KafkaListener(
            topics = "${app.kafka.payment-topic}",
            groupId = "${spring.application.name}")
    public void onPayment(String message) throws JsonProcessingException {
        PaymentEvent event = json.readValue(message, PaymentEvent.class);
        billing.process(event);
    }
}
