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

package com.ecosystems.radar.featureplan.service;

import com.ecosystems.radar.RadarProperties;
import com.ecosystems.radar.feature.exception.TestFailureException;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Prepares an ecosystem ground through the ecosystem and execution-orchestrator APIs. */
@Service
@RequiredArgsConstructor
public class GroundLifecycleClient {

    private final RadarProperties properties;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private String current;

    public void prepare(String ecosystem) {
        if (current != null) {
            stopQuietly(current);
        }
        stopQuietly(ecosystem);
        // The attached runner downloads the ecosystem and renders the ground.
        start(ecosystem);
        waitUntilUp(ecosystem);
        current = ecosystem;
    }

    public void stopCurrent() {
        String ecosystem = current;
        current = null;
        if (ecosystem == null) return;
        try {
            stopQuietly(ecosystem);
        } catch (RuntimeException ignored) {
            // Plan cleanup is best effort; the next prepare also stops stale grounds.
        }
    }

    public void reset() {
        stopCurrent();
    }

    private void createGround(String ecosystem) {
        String url = properties.getEcosystemUrl() + "/api/ecosystems/"
                + encode(ecosystem) + "/createGround";
        send("POST", url);
    }

    private void start(String ecosystem) {
        String url = properties.getOrchestratorUrl() + "/api/grounds/"
                + encode(ecosystem) + "/start?async=true";
        send("POST", url);
    }

    private void waitUntilUp(String ecosystem) {
        long deadline = System.nanoTime()
                + Duration.ofSeconds(properties.getPlanStartTimeoutSeconds()).toNanos();
        String last = "unknown";
        while (true) {
            last = status(ecosystem);
            if ("UP".equals(last)) {
                attachTests(ecosystem);
                return;
            }
            if ("FAILED".equals(last)) {
                throw new TestFailureException("ground " + ecosystem + " failed to start");
            }
            if (System.nanoTime() >= deadline) {
                throw new TestFailureException("timed out waiting for ground " + ecosystem
                        + " to start; last status: " + last);
            }
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new TestFailureException("interrupted while waiting for ground " + ecosystem);
            }
        }
    }

    private void attachTests(String ecosystem) {
        String url = properties.getOrchestratorUrl() + "/api/grounds/"
                + encode(ecosystem) + "/attachTests";
        send("POST", url);
    }

    private String status(String ecosystem) {
        String url = properties.getOrchestratorUrl() + "/api/grounds/"
                + encode(ecosystem) + "/status";
        HttpResponse<String> response = send("GET", url);
        try {
            JsonNode root = mapper.readTree(response.body());
            return root.path("overall").asText("UNKNOWN");
        } catch (IOException e) {
            throw new TestFailureException("cannot parse ground status: " + e.getMessage());
        }
    }

    private void stopQuietly(String ecosystem) {
        String url = properties.getOrchestratorUrl() + "/api/grounds/"
                + encode(ecosystem) + "/stop";
        try {
            HttpResponse<String> response = execute("POST", url);
            if (response.statusCode() != 404 && response.statusCode() != 500
                    && response.statusCode() / 100 != 2) {
                throw new TestFailureException("cannot stop ground " + ecosystem + ": "
                        + response.statusCode());
            }
        } catch (IOException e) {
            throw new TestFailureException("cannot stop ground " + ecosystem + ": " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TestFailureException("interrupted while stopping ground " + ecosystem);
        }
    }

    private HttpResponse<String> send(String method, String url) {
        try {
            return check(method, url, execute(method, url));
        } catch (IOException e) {
            throw new TestFailureException("ground request failed: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TestFailureException("ground request interrupted");
        }
    }

    private HttpResponse<String> execute(String method, String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> check(String method, String url, HttpResponse<String> response) {
        if (response.statusCode() / 100 != 2) {
            throw new TestFailureException("ground request " + method + " " + url
                    + " returned HTTP " + response.statusCode() + ": " + response.body());
        }
        return response;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
