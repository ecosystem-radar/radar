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
import com.example.notification.model.EmailTemplate;
import com.example.notification.web.NotificationRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Turns a purchase notification into an email.
 *
 * The template comes from Redis (or is generated and cached there). The
 * placeholders {@code ${name}} and {@code ${amount}} are replaced, then the
 * email is handed to SMTP. In the Radar ground SMTP points at Mailpit, so the
 * feature can inspect exactly what would have been sent.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final EmailTemplateCache templates;
    private final JavaMailSender mail;
    private final NotificationProperties properties;

    public NotificationService(
            EmailTemplateCache templates,
            JavaMailSender mail,
            NotificationProperties properties) {
        this.templates = templates;
        this.mail = mail;
        this.properties = properties;
    }

    public void sendPurchaseEmail(NotificationRequest request) {
        NotificationProperties.Recipient recipient = properties.users().get(request.userId());
        if (recipient == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "No email mapping for user " + request.userId());
        }

        EmailTemplate template = templates.purchaseTemplate();

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(recipient.email());
        message.setSubject(render(template.subject(), recipient.name(), request.price()));
        message.setText(render(template.body(), recipient.name(), request.price()));

        mail.send(message);
        log.info("Purchase email sent to {} for product {} and amount {}",
                recipient.email(), request.productId(), request.price());
    }

    private static String render(String template, String userName, long amount) {
        return template
                .replace("${name}", userName)
                .replace("${amount}", Long.toString(amount));
    }
}
