/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.orchestration.runner;

import com.ecosystems.radar.feature.model.FeatureExecutionResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Stateless client for the runner's internal ground/feature API. */
@Service
@RequiredArgsConstructor
public class RunnerClient {

    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newHttpClient();
    @Value("${radar.runner-url:http://host.docker.internal:8091}")
    private String runnerUrl;

    public String startGround(String projectId, String branchId, String ecosystemId) {
        JsonNode started = post("/internal/runner/grounds/start",
                Map.of("projectId", projectId, "branchId", branchId, "ecosystemId", ecosystemId));
        String groundId = started.path("groundId").asText(null);
        if (groundId == null || groundId.isBlank()) {
            throw new IllegalStateException("runner did not return a ground id");
        }
        return groundId;
    }

    public FeatureExecutionResult runFeature(String groundId, String projectId, String branchId, String featureId) {
        try {
            JsonNode result = post("/internal/runner/features/run",
                    Map.of("groundId", groundId, "projectId", projectId, "branchId", branchId,
                            "featureId", featureId));
            return json.treeToValue(result, FeatureExecutionResult.class);
        } catch (Exception error) {
            throw new IllegalStateException("runner feature failed: " + error.getMessage(), error);
        }
    }

    public void stopGround(String groundId) {
        if (groundId == null || groundId.isBlank()) return;
        try {
            post("/internal/runner/grounds/stop", Map.of("groundId", groundId));
        } catch (Exception ignored) {
        }
    }

    private JsonNode post(String path, Object body) {
        try {
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(runnerUrl + path))
                    .timeout(Duration.ofMinutes(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException(path + " returned " + response.statusCode() + ": " + response.body());
            }
            return json.readTree(response.body());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(path + " interrupted", error);
        } catch (java.io.IOException error) {
            throw new IllegalStateException(path + " failed: " + error.getMessage(), error);
        }
    }
}
