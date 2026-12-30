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

package com.ecosystem.radar.runtime.service;

import com.ecosystem.radar.runtime.dto.RuntimeDto;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RuntimeCatalogClient {
    private static final Logger log = LoggerFactory.getLogger(RuntimeCatalogClient.class);
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @Value("${radar.hub-url:http://localhost:8098}")
    private String hubUrl;

    public List<RuntimeDto> builtIn() {
        try {
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(
                            URI.create(hubUrl + "/extensions/runtimes/catalog.json"))
                    .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return List.of();
            List<RuntimeDto> result = new ArrayList<>();
            for (JsonNode node : json.readTree(response.body()).path("runtimes")) {
                String name = node.path("name").asText();
                String version = node.path("version").asText();
                List<String> tags = new ArrayList<>();
                node.path("tags").forEach(tag -> tags.add(tag.asText()));
                result.add(new RuntimeDto("builtin:" + name + "@" + version, name, version,
                        node.path("image").asText(), node.path("port").asInt(8000),
                        node.path("healthPath").asText("/health"),
                        node.path("executePath").asText("/execute"),
                        node.path("description").asText(""), true,
                        tags.isEmpty() ? List.of(name) : List.copyOf(tags)));
            }
            return result;
        } catch (Exception error) {
            log.warn("cannot read runtime catalog from hub: {}", error.getMessage());
            return List.of();
        }
    }
}
