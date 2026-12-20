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

package com.example.billing.client;

import com.example.billing.event.PaymentEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Small REST client for the notification service.
 *
 * Radar starts the whole ground before a feature runs, so both services are
 * already up when a payment event reaches this call.
 */
@Component
public class NotificationClient {

    private final RestClient client;

    public NotificationClient(
            RestClient.Builder builder,
            @Value("${app.notification-service-url}") String notificationServiceUrl) {
        this.client = builder.baseUrl(notificationServiceUrl).build();
    }

    public void notifyPurchase(PaymentEvent event) {
        NotificationRequest request =
                new NotificationRequest(event.userId(), event.productId(), event.price());

        // POST http://notifications-service:8080/api/notifications
        client.post()
                .uri("/api/notifications")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }
}
