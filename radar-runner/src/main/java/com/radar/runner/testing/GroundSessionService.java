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

import lombok.NonNull;
import com.radar.runner.backend.dockermac.dockercompose.service.DockerComposeService;
import com.ecosystems.ground.model.Ground;
import com.radar.runner.render.GroundRenderer;
import com.radar.runner.testing.model.GroundSession;
import java.time.Instant;
import java.util.Map;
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
    private final FeatureTestContainerService testContainer;

    private final Object lock = new Object();
    private volatile GroundSession active;

    public GroundSession start(@NonNull String branchId, @NonNull String ecosystemId) {
        return start(branchId, ecosystemId, Map.of());
    }

    public GroundSession start(@NonNull String branchId, @NonNull String ecosystemId,
                               @NonNull Map<String, String> variables) {
        synchronized (lock) {
            stopActive();
            testContainer.abortAll();
            String groundId = groundId(branchId, ecosystemId);
            log.info("starting ground {} for branch {}", ecosystemId, branchId);
            Ground ground = renderer.render(ecosystemId, branchId, variables);
            var result = compose.start(ground);
            if (result.getExitCode() != 0) {
                throw new IllegalStateException("ground " + ecosystemId + " failed to start: "
                        + String.join("\n", result.getOutput()));
            }
            active = new GroundSession(groundId, branchId, ecosystemId, ground, Instant.now());
            return active;
        }
    }


    public GroundSession require(@NonNull String groundId) {
        GroundSession session = active;
        if (session == null || !session.getId().equals(groundId)) {
            throw new IllegalStateException("ground is not active: " + groundId);
        }
        return session;
    }

    public void stop(@NonNull String groundId) {
        synchronized (lock) {
            if (active == null || !active.getId().equals(groundId)) return;
            stopActive();
        }
    }

    private void stopActive() {
        GroundSession session = active;
        active = null;
        testContainer.abortAll();
        if (session == null) return;
        try {
            compose.stop(session.getGround());
        } catch (RuntimeException error) {
            log.warn("cannot stop ground {}: {}", session.getEcosystem(), error.getMessage());
        }
    }

    private static String groundId(String branchId, String ecosystemId) {
        return branchId + ":" + ecosystemId;
    }

}
