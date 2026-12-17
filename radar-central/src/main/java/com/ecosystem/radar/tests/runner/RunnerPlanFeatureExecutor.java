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

package com.ecosystem.radar.tests.runner;

import com.ecosystems.radar.feature.model.FeatureExecutionResult;
import com.ecosystems.radar.featureplan.service.PlanFeatureExecutor;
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

@Service
@RequiredArgsConstructor
public class RunnerPlanFeatureExecutor implements PlanFeatureExecutor {

    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newHttpClient();
    @Value("${radar.runner-url:http://host.docker.internal:8091}")
    private String runnerUrl;

    private String groundId;
    private String ecosystem;

    @Override
    public synchronized FeatureExecutionResult run(String projectId, String branchId, String ecosystem, String feature) {
        try {
            if (groundId == null || !ecosystem.equals(this.ecosystem)) {
                reset();
                JsonNode started = post("/internal/runner/grounds/start",
                        Map.of("projectId", projectId, "branchId", branchId, "ecosystem", ecosystem));
                groundId = started.path("groundId").asText(null);
                this.ecosystem = ecosystem;
            }
            JsonNode result = post("/internal/runner/features/run",
                    Map.of("groundId", groundId, "projectId", projectId, "branchId", branchId, "featureId", feature));
            return json.treeToValue(result, FeatureExecutionResult.class);
        } catch (Exception error) {
            reset();
            throw new IllegalStateException("runner feature failed: " + error.getMessage(), error);
        }
    }

    @Override
    public synchronized void reset() {
        String id = groundId;
        groundId = null;
        ecosystem = null;
        if (id == null) return;
        try {
            post("/internal/runner/grounds/stop", Map.of("groundId", id));
        } catch (Exception ignored) {
        }
    }

    private JsonNode post(String path, Object body) throws Exception {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(runnerUrl + path))
                .timeout(Duration.ofMinutes(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(),
                HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException(path + " returned " + response.statusCode() + ": " + response.body());
        }
        return json.readTree(response.body());
    }
}
