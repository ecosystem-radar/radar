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

package com.radar.runner.testing;

import com.radar.runner.backend.dockermac.dockercompose.service.DockerComposeService;
import com.radar.runner.config.LocalRunnerProperties;
import com.radar.runner.render.GroundName;
import com.radar.runner.render.GroundRenderer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Owns one reusable ground at a time and stops any older ground before a new one. */
@Service
@RequiredArgsConstructor
public class GroundSessionService {

    private static final Logger log = LoggerFactory.getLogger(GroundSessionService.class);

    private final GroundRenderer renderer;
    private final DockerComposeService compose;
    private final LocalRunnerProperties properties;
    private final FeatureTestContainerService testContainer;

    private final Object lock = new Object();
    private volatile GroundSession active;

    public GroundSession start(String projectId, String branchId, String ecosystemId) {
        synchronized (lock) {
            stopActive();
            testContainer.abortAll();
            String name = ecosystemName(ecosystemId);
            String groundName = GroundName.of(name, branchId);
            log.info("starting ground {} for project {} branch {}", ecosystemId, projectId, branchId);
            renderer.render(ecosystemId, branchId);
            var result = compose.start(groundName);
            if (result.getExitCode() != 0) {
                throw new IllegalStateException("ground " + ecosystemId + " failed to start: "
                        + String.join("\n", result.getOutput()));
            }
            active = new GroundSession(UUID.randomUUID().toString(), projectId, branchId, ecosystemId, groundName,
                    properties.getGroundDirectory().resolve(groundName).toAbsolutePath().normalize(),
                    groundName + "-ground_default", Instant.now());
            return active;
        }
    }

    private static String ecosystemName(String ecosystemId) {
        String file = ecosystemId.substring(ecosystemId.lastIndexOf('/') + 1);
        return file.endsWith(".json") ? file.substring(0, file.length() - 5) : file;
    }

    public GroundSession require(String groundId) {
        GroundSession session = active;
        if (session == null || !session.id().equals(groundId)) {
            throw new IllegalStateException("ground is not active: " + groundId);
        }
        return session;
    }

    public void stop(String groundId) {
        synchronized (lock) {
            if (active == null || !active.id().equals(groundId)) return;
            stopActive();
        }
    }

    public GroundSession active() {
        return active;
    }

    private void stopActive() {
        GroundSession session = active;
        active = null;
        testContainer.abortAll();
        if (session == null) return;
        try {
            compose.stop(session.groundName());
        } catch (RuntimeException error) {
            log.warn("cannot stop ground {}: {}", session.ecosystem(), error.getMessage());
        }
    }

    public record GroundSession(String id, String projectId, String branchId, String ecosystem, String groundName,
                                java.nio.file.Path directory, String network, Instant startedAt) {
    }
}
