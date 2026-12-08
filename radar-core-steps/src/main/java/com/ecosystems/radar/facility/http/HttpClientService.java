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

package com.ecosystems.radar.facility.http;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.model.ScanContext;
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
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class HttpClientService {

    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public void execute(ScanContext context, String method, String url,
                        Map<String, String> query, JsonNode body) {
        String target = url;
        if (query != null && !query.isEmpty()) {
            String suffix = query.entrySet().stream()
                    .map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)
                            + "=" + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                    .collect(Collectors.joining("&"));
            target += (url.contains("?") ? "&" : "?") + suffix;
        }
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(target))
                    .timeout(Duration.ofSeconds(30))
                    .header("Accept", "application/json");
            Object requestHeaders = context.headers().get("httpRequestHeaders");
            if (requestHeaders instanceof Map<?, ?> headers) {
                headers.forEach((name, value) -> builder.header(String.valueOf(name), String.valueOf(value)));
            }
            if (body != null) {
                builder.header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
            } else {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            }
            HttpResponse<String> response = send(builder.build());
            Object parsed;
            if (response.body() == null || response.body().isBlank()) {
                parsed = mapper.getNodeFactory().nullNode();
            } else {
                try {
                    parsed = mapper.readTree(response.body());
                } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                    parsed = response.body();
                }
            }
            context.setBody(parsed);
            context.headers().put("httpStatus", response.statusCode());
            Map<String, String> responseHeaders = new java.util.LinkedHashMap<>();
            response.headers().map().forEach((name, values) -> responseHeaders.put(
                    name.toLowerCase(), values.isEmpty() ? "" : values.get(0)));
            context.headers().put("httpResponseHeaders", responseHeaders);
        } catch (IOException e) {
            throw new TestFailureException("HTTP request failed: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TestFailureException("HTTP request interrupted");
        }
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        IOException last = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                return http.send(request, HttpResponse.BodyHandlers.ofString());
            } catch (IOException error) {
                last = error;
                if (attempt == 3) {
                    throw error;
                }
                Thread.sleep(300);
            }
        }
        throw last;
    }
}
