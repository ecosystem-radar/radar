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

package com.ecosystems.radar.library.mail;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Mailpit API client and shared mailbox actions. */
@Service
@RequiredArgsConstructor
public class MailActions {

    /** Context header containing the message selected by wait-for-email. */
    public static final String MESSAGE_HEADER = "mailMessage";

    private static final Duration DEFAULT_WAIT = Duration.ofMinutes(3);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(250);
    private static final Pattern DURATION = Pattern.compile("^(\\d+)\\s*(ms|s|m|h)?$", Pattern.CASE_INSENSITIVE);

    private final TestStepResourcesRepository resources;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public record MailMessage(String id, String recipient, String from, String subject,
                              String text, String html) {
    }

    public void clear(ScanContext context) {
        String connection = required(context.parameters(), "connection");
        request(connection, "DELETE", "/api/v1/messages");
    }

    public StepExecutionResultData waitForEmail(ScanContext context) {
        String connection = required(context.parameters(), "connection");
        String recipient = required(context.parameters(), "recipient");
        String subject = required(context.parameters(), "subject");
        String seconds = context.parameters().get("seconds");
        Duration timeout = seconds == null || seconds.isBlank() ? DEFAULT_WAIT : duration(seconds);
        if (timeout == null) {
            return StepExecutionResultData.failure("invalid email wait duration: " + seconds,
                    MailAttachments.state("recipient", recipient, "subject", subject, "seconds", seconds));
        }
        long deadline = System.nanoTime() + timeout.toNanos();

        while (true) {
            JsonNode summary = findMessage(connection, recipient, subject);
            if (summary != null) {
                MailMessage message = detail(connection, summary, recipient);
                Map<String, String> stored = new java.util.LinkedHashMap<>();
                stored.put("id", message.id());
                stored.put("recipient", message.recipient());
                stored.put("from", message.from());
                stored.put("subject", message.subject());
                stored.put("text", message.text());
                stored.put("html", message.html());
                context.headers().put(MESSAGE_HEADER, stored);
                context.setBody(message.text());
                return StepExecutionResultData.success();
            }
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) {
                return StepExecutionResultData.failure("timed out after " + timeoutText(timeout)
                        + " waiting for email to '" + recipient + "' with subject '" + subject + "'",
                        MailAttachments.state("recipient", recipient, "subject", subject,
                                "timeout", timeoutText(timeout)));
            }
            sleep(Math.min(POLL_INTERVAL.toMillis(), Math.max(1, TimeUnit.NANOSECONDS.toMillis(remaining))));
        }
    }

    public StepExecutionResultData bodyContains(ScanContext context) {
        String expected = required(context.parameters(), "text");
        Object stored = context.headers().get(MESSAGE_HEADER);
        if (!(stored instanceof Map<?, ?> message)) {
            return StepExecutionResultData.failure("Email body contains requires a preceding wait-for-email step",
                    MailAttachments.state("expectedText", expected));
        }
        String text = text(message.get("text"));
        String html = text(message.get("html"));
        if (!(text + "\n" + html).contains(expected)) {
            var attachments = new java.util.ArrayList<>(MailAttachments.from(context));
            attachments.addAll(MailAttachments.state("expectedText", expected));
            return StepExecutionResultData.failure("email to '" + text(message.get("recipient"))
                    + "' with subject '" + text(message.get("subject"))
                    + "' does not contain '" + expected + "' in its body", attachments);
        }
        return StepExecutionResultData.success();
    }

    public StepExecutionResultData countEquals(ScanContext context) {
        String connection = required(context.parameters(), "connection");
        String recipient = required(context.parameters(), "recipient");
        String expectedText = required(context.parameters(), "count");
        int expected;
        try {
            expected = Integer.parseInt(expectedText);
        } catch (NumberFormatException error) {
            return StepExecutionResultData.failure("email count must be an integer: " + expectedText,
                    MailAttachments.state("recipient", recipient, "expectedCount", expectedText));
        }
        int actual = 0;
        for (JsonNode message : messages(connection)) {
            if (isRecipient(message, recipient)) {
                actual++;
            }
        }
        if (actual != expected) {
            return StepExecutionResultData.failure("expected " + expected + " email(s) to '" + recipient
                    + "' but found " + actual,
                    MailAttachments.state("recipient", recipient, "expectedCount", expected, "actualCount", actual));
        }
        return StepExecutionResultData.success();
    }

    private JsonNode findMessage(String connection, String recipient, String subject) {
        for (JsonNode message : messages(connection)) {
            if (subject.equals(message.path("Subject").asText(""))
                    && isRecipient(message, recipient)) {
                return message;
            }
        }
        return null;
    }

    private boolean isRecipient(JsonNode message, String recipient) {
        JsonNode to = message.path("To");
        if (!to.isArray()) {
            return false;
        }
        for (JsonNode address : to) {
            if (recipient.equalsIgnoreCase(address.path("Address").asText(""))) {
                return true;
            }
        }
        return false;
    }

    private JsonNode messages(String connection) {
        String body = request(connection, "GET", "/api/v1/messages?limit=1000");
        JsonNode root;
        try {
            root = mapper.readTree(body);
        } catch (IOException error) {
            throw new TestFailureException("cannot parse Mailpit messages response: " + error.getMessage(), error);
        }
        JsonNode messages = root.path("messages");
        if (!messages.isArray()) {
            throw new TestFailureException("Mailpit response has no messages array");
        }
        return messages;
    }

    private MailMessage detail(String connection, JsonNode summary, String recipient) {
        String id = summary.path("ID").asText("");
        if (id.isBlank()) {
            throw new TestFailureException("Mailpit message has no ID");
        }
        String body = request(connection, "GET", "/api/v1/message/"
                + URLEncoder.encode(id, StandardCharsets.UTF_8).replace("+", "%20"));
        JsonNode detail;
        try {
            detail = mapper.readTree(body);
        } catch (IOException error) {
            throw new TestFailureException("cannot parse Mailpit message response: " + error.getMessage(), error);
        }
        return new MailMessage(
                id,
                recipient,
                detail.path("From").path("Address").asText(""),
                detail.path("Subject").asText(""),
                detail.path("Text").asText(""),
                detail.path("HTML").asText(""));
    }

    private String request(String connection, String method, String path) {
        String baseUrl = baseUrl(connection);
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Accept", "application/json")
                    .method(method, HttpRequest.BodyPublishers.noBody())
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new TestFailureException("Mailpit API " + method + " " + path
                        + " failed with HTTP " + response.statusCode() + ": " + response.body());
            }
            return response.body() == null ? "" : response.body();
        } catch (IOException error) {
            throw new TestFailureException("Mailpit API request failed: " + error.getMessage(), error);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new TestFailureException("Mailpit API request interrupted", error);
        }
    }

    private String baseUrl(String connection) {
        Map<String, Object> variables = resources.variables(connection);
        Object value = variables.getOrDefault("url", variables.get("baseUrl"));
        if (value == null || String.valueOf(value).isBlank()) {
            throw new TestFailureException("mail connection " + connection + " has no url");
        }
        String url = String.valueOf(value).trim();
        if (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String required(Map<String, String> parameters, String name) {
        String value = parameters.get(name);
        if (value == null || value.isBlank()) {
            throw new TestFailureException("step parameter '" + name + "' is required");
        }
        return value;
    }

    private static Duration duration(String raw) {
        Matcher matcher = DURATION.matcher(raw.trim());
        if (!matcher.matches()) {
            return null;
        }
        long value;
        try {
            value = Long.parseLong(matcher.group(1));
        } catch (NumberFormatException error) {
            return null;
        }
        String unit = matcher.group(2);
        if (unit == null) {
            return Duration.ofSeconds(value);
        }
        return switch (unit.toLowerCase(Locale.ROOT)) {
            case "ms" -> Duration.ofMillis(value);
            case "s" -> Duration.ofSeconds(value);
            case "m" -> Duration.ofMinutes(value);
            case "h" -> Duration.ofHours(value);
            default -> null;
        };
    }

    private static String timeoutText(Duration timeout) {
        long seconds = Math.max(0, timeout.toSeconds());
        if (seconds >= 60 && seconds % 60 == 0) {
            return (seconds / 60) + "m";
        }
        return seconds + "s";
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new TestFailureException("email wait interrupted", error);
        }
    }
}
