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

package com.radar.runner.attach;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.radar.runner.extensions.HubCacheService;
import com.radar.runner.home.RunnerConfig;
import com.radar.runner.home.RunnerHome;
import com.radar.runner.home.RunnerPaths;
import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Attaches this runner by id to radar-central and syncs radar-hub afterwards. */
@Service
@RequiredArgsConstructor
public class RunnerAttachService {

    private static final Logger log = LoggerFactory.getLogger(RunnerAttachService.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    private final RunnerHome home;
    private final RunnerPaths paths;
    private final HubCacheService cache;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    private volatile boolean attached;
    private volatile Instant lastHeartbeat = Instant.EPOCH;
    private volatile boolean warnedMissingId;

    @PostConstruct
    void initialize() {
        home.initialize();
        if (home.getConfig().getRunnerId() == null || home.getConfig().getRunnerId().isBlank()) {
            warnMissingId();
        }
    }

    @Scheduled(fixedDelay = 10_000)
    public void attach() {
        RunnerConfig config = home.getConfig();
        if (config == null) config = home.initialize();
        if (config.getRunnerId() == null || config.getRunnerId().isBlank()) {
            warnMissingId();
            return;
        }
        if (!attached) {
            try {
                String body = json.writeValueAsString(java.util.Map.of(
                        "id", config.getRunnerId(), "type", config.getRunnerType()));
                HttpResponse<String> response = http.send(HttpRequest.newBuilder(
                                URI.create(config.getCentralUrl() + "/api/runners/attach"))
                        .timeout(TIMEOUT)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                        HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    attached = true;
                    lastHeartbeat = Instant.now();
                    log.info("runner {} attached to radar-central project {}", config.getRunnerId(),
                            json.readTree(response.body()).path("projectName").asText());
                    cache.sync();
                } else {
                    log.warn("runner attach rejected by radar-central: HTTP {} {}", response.statusCode(),
                            response.body());
                }
            } catch (Exception error) {
                log.warn("cannot attach runner {} to {}: {}", config.getRunnerId(), config.getCentralUrl(),
                        error.getMessage());
            }
            return;
        }
        if (Instant.now().isAfter(lastHeartbeat.plusSeconds(30))) {
            try {
                http.send(HttpRequest.newBuilder(URI.create(config.getCentralUrl()
                                + "/api/runners/" + config.getRunnerId() + "/heartbeat"))
                        .timeout(TIMEOUT).POST(HttpRequest.BodyPublishers.noBody()).build(),
                        HttpResponse.BodyHandlers.discarding());
                lastHeartbeat = Instant.now();
            } catch (Exception error) {
                log.warn("runner heartbeat failed: {}", error.getMessage());
            }
        }
    }

    public boolean attached() {
        return attached;
    }

    private void warnMissingId() {
        if (!warnedMissingId) {
            warnedMissingId = true;
            log.warn("runner id is empty; create a runner on the project CI/CD page and set runner.id in {}",
                    paths.getConfigFile());
        }
    }
}
