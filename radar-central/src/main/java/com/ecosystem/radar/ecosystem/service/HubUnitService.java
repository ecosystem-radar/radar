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

package com.ecosystem.radar.ecosystem.service;

import lombok.NonNull;
import com.ecosystem.radar.ecosystem.dto.UnitCatalogDto;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.Yaml;

/** Reads unit metadata/source from radar-hub without baking unit classes into central. */
@Service
@RequiredArgsConstructor
public class HubUnitService {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    @Value("${radar.hub-url:http://localhost:8098}")
    private String hubUrl;

    public List<UnitCatalogDto> units() {
        try {
            JsonNode catalog = json.readTree(get(hubUrl + "/extensions/units/catalog.json"));
            List<UnitCatalogDto> result = new ArrayList<>();
            for (JsonNode entry : catalog.path("units")) {
                String type = entry.path("type").asText();
                String version = entry.path("version").asText();
                String source = source(type, version).path("content").asText("");
                @SuppressWarnings("unchecked")
                Map<String, Object> data = new Yaml().load(source);
                if (data == null) data = Map.of();
                List<String> tags = data.get("tags") instanceof List<?> values
                        ? values.stream().map(String::valueOf).toList()
                        : List.of(type);
                result.add(new UnitCatalogDto(
                        type + "-" + version,
                        type,
                        version,
                        String.valueOf(data.getOrDefault("description", "")),
                        Boolean.parseBoolean(String.valueOf(data.getOrDefault("healthchecked", false))),
                        tags));
            }
            return List.copyOf(result);
        } catch (Exception error) {
            throw new IllegalStateException("cannot read unit catalog from " + hubUrl, error);
        }
    }

    public JsonNode source(@NonNull String type, @NonNull String version) {
        try {
            return json.readTree(get(hubUrl + "/extensions/units/"
                    + encode(type) + "/" + encode(version) + "/source"));
        } catch (Exception error) {
            throw new IllegalStateException("cannot read unit source " + type + " " + version, error);
        }
    }

    private String get(String url) throws IOException, InterruptedException {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(url))
                .timeout(TIMEOUT).GET().build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException(url + " returned " + response.statusCode());
        }
        return response.body();
    }

    private static String encode(String value) {
        return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
    }
}
