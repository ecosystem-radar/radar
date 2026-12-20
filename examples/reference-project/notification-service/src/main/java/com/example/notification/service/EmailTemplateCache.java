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
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Loads the purchase email template through Redis.
 *
 * The first call generates the template from the files under
 * {@code email-templates/} and stores its JSON form in Redis. Later calls read
 * the same Redis value instead of generating the template again. The Radar
 * feature checks that this key exists after the email has been sent.
 */
@Service
public class EmailTemplateCache {

    private static final Logger log = LoggerFactory.getLogger(EmailTemplateCache.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final NotificationProperties properties;

    public EmailTemplateCache(
            StringRedisTemplate redis,
            ObjectMapper json,
            NotificationProperties properties) {
        this.redis = redis;
        this.json = json;
        this.properties = properties;
    }

    public EmailTemplate purchaseTemplate() {
        String key = properties.templateKey();
        String cached = redis.opsForValue().get(key);

        if (cached != null) {
            log.info("Using cached email template from Redis key '{}'", key);
            try {
                return json.readValue(cached, EmailTemplate.class);
            } catch (JsonProcessingException error) {
                throw new IllegalStateException("Cached email template is not valid JSON", error);
            }
        }

        EmailTemplate template = new EmailTemplate(
                read("email-templates/purchase-subject.txt"),
                read("email-templates/purchase-body.txt"));

        try {
            redis.opsForValue().set(key, json.writeValueAsString(template));
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Could not serialize email template", error);
        }

        log.info("Email template generated from classpath files and cached in Redis key '{}'", key);
        return template;
    }

    private static String read(String path) {
        try (InputStream input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException error) {
            throw new IllegalStateException("Could not read email template " + path, error);
        }
    }
}
