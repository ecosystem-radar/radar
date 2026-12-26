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

package com.example.notification.service;

import com.example.notification.config.NotificationProperties;
import com.example.notification.model.PaymentEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Turns a payment event into an email.
 *
 * The subject and body are kept inline to keep this example focused on the
 * GitLab pipeline. The recipient comes from application configuration and the
 * email is handed to SMTP. In the Radar ground SMTP points at Mailpit, so the
 * feature can inspect exactly what would have been sent.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final String SUBJECT = "Payment received";

    private final JavaMailSender mail;
    private final NotificationProperties properties;

    public NotificationService(JavaMailSender mail, NotificationProperties properties) {
        this.mail = mail;
        this.properties = properties;
    }

    public void sendPurchaseEmail(PaymentEvent event) {
        NotificationProperties.Recipient recipient = properties.users().get(event.userId());
        if (recipient == null) {
            throw new IllegalArgumentException("No email mapping for user " + event.userId());
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(recipient.email());
        message.setSubject(SUBJECT);
        message.setText("Hi " + recipient.name() + ",\n\n"
                + "Your payment of $" + event.price() + " was successful.\n\n"
                + "Thank you,\nGitLab Java Example");

        mail.send(message);
        log.info("Purchase email sent to {} for product {} and amount {}",
                recipient.email(), event.productId(), event.price());
    }
}
