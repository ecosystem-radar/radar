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

package com.ecosystems.orchestrator.ground.service;

import com.ecosystems.orchestrator.ground.model.GroundState;
import com.ecosystems.orchestrator.ground.model.GroundStateSnapshot;
import com.ecosystems.orchestrator.ground.model.GroundStatus;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Service;

/** Holds the authoritative in-memory state of every known ground. */
@Service
public class GroundStateService {

    private final ConcurrentMap<String, GroundStateSnapshot> snapshots = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, GroundStatus> lastStatuses = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, ConcurrentMap<String, Instant>> componentUps =
            new ConcurrentHashMap<>();

    public void starting(String ecosystem) {
        Instant now = Instant.now();
        snapshots.put(ecosystem, new GroundStateSnapshot(GroundState.STARTING, "", now, now, null));
        lastStatuses.remove(ecosystem);
        componentUps.remove(ecosystem);
    }

    public void up(String ecosystem) {
        Instant now = Instant.now();
        GroundStateSnapshot current = snapshots.get(ecosystem);
        if (current == null) {
            throw new IllegalStateException("ground has not been started: " + ecosystem);
        }
        snapshots.put(ecosystem, new GroundStateSnapshot(
                GroundState.UP, "", now, current.getStartedAt(), now));
    }

    public void stopping(String ecosystem) {
        Instant now = Instant.now();
        GroundStateSnapshot current = snapshots.get(ecosystem);
        if (current == null) return;
        snapshots.put(ecosystem, new GroundStateSnapshot(
                GroundState.STOPPING, "", now, current.getStartedAt(), current.getUpAt()));
    }

    public void failed(String ecosystem, String message) {
        Instant now = Instant.now();
        GroundStateSnapshot current = snapshots.get(ecosystem);
        if (current == null) {
            throw new IllegalStateException("ground has not been started: " + ecosystem);
        }
        snapshots.put(ecosystem, new GroundStateSnapshot(
                GroundState.FAILED, message == null ? "" : message,
                now, current.getStartedAt(), current.getUpAt()));
    }

    public void stopped(String ecosystem) {
        snapshots.put(ecosystem, new GroundStateSnapshot(GroundState.STOPPED, "", Instant.now(), null, null));
        lastStatuses.remove(ecosystem);
        componentUps.remove(ecosystem);
    }

    public GroundStateSnapshot getSnapshot(String ecosystem) {
        return snapshots.getOrDefault(ecosystem,
                new GroundStateSnapshot(GroundState.STOPPED, "", Instant.now(), null, null));
    }

    public void updateStatus(String ecosystem, GroundStatus status) {
        if (status != null) {
            lastStatuses.put(ecosystem, status);
        }
    }

    public GroundStatus lastStatus(String ecosystem) {
        return lastStatuses.get(ecosystem);
    }

    public Instant recordComponentUp(String ecosystem, String component) {
        GroundStateSnapshot snapshot = snapshots.get(ecosystem);
        if (snapshot == null || snapshot.getStartedAt() == null) {
            return null;
        }
        return componentUps
                .computeIfAbsent(ecosystem, key -> new ConcurrentHashMap<>())
                .computeIfAbsent(component, key -> Instant.now());
    }

    public Instant componentUpAt(String ecosystem, String component) {
        ConcurrentMap<String, Instant> components = componentUps.get(ecosystem);
        return components == null ? null : components.get(component);
    }
}
