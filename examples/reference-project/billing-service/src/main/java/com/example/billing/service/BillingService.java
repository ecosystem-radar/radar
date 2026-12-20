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

package com.example.billing.service;

import com.example.billing.client.NotificationClient;
import com.example.billing.event.PaymentEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Contains the billing use case:
 *
 * <ol>
 *   <li>save the payment in the {@code payments} table;</li>
 *   <li>call the notification service over REST.</li>
 * </ol>
 *
 * Saving happens before the call, so a successful email means the database
 * record was already written.
 */
@Service
public class BillingService {

    private static final Logger log = LoggerFactory.getLogger(BillingService.class);

    private final JdbcTemplate jdbc;
    private final NotificationClient notifications;

    public BillingService(JdbcTemplate jdbc, NotificationClient notifications) {
        this.jdbc = jdbc;
        this.notifications = notifications;
    }

    public void process(PaymentEvent event) {
        jdbc.update(
                "INSERT INTO payments (user_id, product_id, price) VALUES (?, ?, ?)",
                event.userId(), event.productId(), event.price());

        log.info("Payment saved: userId={} productId={} price={}",
                event.userId(), event.productId(), event.price());

        notifications.notifyPurchase(event);
    }
}
