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

package com.ecosystem.radar.runprofile.service;

import com.ecosystem.radar.runprofile.dto.RunProfileDto;
import com.ecosystem.radar.runprofile.dto.RunProfileRunDto;
import com.ecosystem.radar.runprofile.entity.RunProfileEntity;
import com.ecosystem.radar.runprofile.repository.RunProfileRepository;
import com.ecosystem.radar.user.entity.UserEntity;
import com.ecosystem.radar.user.repository.UserRepository;
import com.ecosystems.radar.featureplan.model.FeaturePlanSummary;
import com.ecosystems.radar.featureplan.repository.FeaturePlanRepository;
import com.ecosystems.radar.featureplan.service.FeaturePlanExecutionService;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class RunProfileService {

    private final RunProfileRepository profiles;
    private final UserRepository users;
    private final FeaturePlanRepository plans;
    private final FeaturePlanExecutionService executions;

    @Transactional(readOnly = true)
    public RunProfileDto getFeature(UUID userId, String featureId) {
        return profiles.findByUser_IdAndTargetKey(userId, targetKey("FEATURE", featureId))
                .map(this::toDto)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Run profile not found"));
    }

    @Transactional(readOnly = true)
    public RunProfileDto getPlan(UUID userId, String planId) {
        return profiles.findByUser_IdAndTargetKey(userId, targetKey("PLAN", planId))
                .map(this::toDto)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Run profile not found"));
    }

    public RunProfileDto ensureFeature(UUID userId, String featureId, String ecosystemId) {
        if (!featureId.contains("/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Feature id is required");
        }
        if (ecosystemId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ecosystem is required");
        }
        String project = projectId(featureId);
        String relativeFeature = projectRelativePath(featureId);
        String relativeEcosystem = projectRelativePath(ecosystemId);
        String featureName = relativeFeature.substring(relativeFeature.lastIndexOf('/') + 1)
                .replaceFirst("\\.rfl$", "")
                .replaceAll("[^A-Za-z0-9._-]+", "-");
        String temporaryPlan = "/" + project + "/tests/plans/tmp/" + featureName + "-tmp-plan.yaml";
        if (!plans.exists(temporaryPlan)) {
            String yaml = "name: " + yaml(featureName + "-tmp-plan") + "\n"
                    + "displayName: " + yaml(featureName + " temporary plan") + "\n"
                    + "description: " + yaml("Temporary plan for " + featureId) + "\n"
                    + "features:\n"
                    + "  - feature: " + yaml(relativeFeature) + "\n"
                    + "    ecosystem: " + yaml(relativeEcosystem) + "\n";
            plans.create(temporaryPlan, yaml);
        }
        RunProfileEntity profile = profiles.findByUser_IdAndTargetKey(userId, targetKey("FEATURE", featureId))
                .orElseGet(RunProfileEntity::new);
        if (profile.getId() == null) {
            profile.setUser(user(userId));
            profile.setTargetKey(targetKey("FEATURE", featureId));
            profile.setKind("FEATURE");
            profile.setCreatedAt(Instant.now());
        }
        profile.setFeatureId(featureId);
        profile.setEcosystemId(ecosystemId);
        profile.setPlanId(temporaryPlan);
        profile.setTemporaryPlanId(temporaryPlan);
        profile.setUpdatedAt(Instant.now());
        return toDto(profiles.save(profile));
    }

    public RunProfileDto ensurePlan(UUID userId, String planId) {
        if (planId.isBlank() || !plans.exists(planId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Plan not found");
        }
        if (planId.contains("/tmp/") || planId.endsWith("-tmp-plan.yaml")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Temporary plans are not selectable");
        }
        RunProfileEntity profile = profiles.findByUser_IdAndTargetKey(userId, targetKey("PLAN", planId))
                .orElseGet(RunProfileEntity::new);
        if (profile.getId() == null) {
            profile.setUser(user(userId));
            profile.setTargetKey(targetKey("PLAN", planId));
            profile.setKind("PLAN");
            profile.setCreatedAt(Instant.now());
        }
        profile.setFeatureId(null);
        profile.setEcosystemId(null);
        profile.setPlanId(planId);
        profile.setTemporaryPlanId(null);
        profile.setUpdatedAt(Instant.now());
        return toDto(profiles.save(profile));
    }

    public RunProfileRunDto run(UUID userId, UUID profileId) {
        RunProfileEntity profile = profile(userId, profileId);
        String runId = executions.start(profile.getPlanId()).getId();
        profile.setLastRunAt(Instant.now());
        profile.setLastRunSuccess(null);
        profile.setUpdatedAt(Instant.now());
        RunProfileEntity saved = profiles.save(profile);
        watchCompletion(saved.getId(), runId);
        return new RunProfileRunDto(toDto(saved), runId);
    }

    public RunProfileDto finish(UUID userId, UUID profileId, boolean success) {
        RunProfileEntity profile = profile(userId, profileId);
        profile.setLastRunAt(Instant.now());
        profile.setLastRunSuccess(success);
        profile.setUpdatedAt(Instant.now());
        return toDto(profiles.save(profile));
    }

    private void watchCompletion(UUID profileId, String runId) {
        Thread.ofVirtual().start(() -> {
            for (int attempt = 0; attempt < 600; attempt += 1) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
                var state = executions.get(runId);
                if (state.isEmpty() || "RUNNING".equals(state.get().getStatus())) {
                    continue;
                }
                profiles.findById(profileId).ifPresent(profile -> {
                    profile.setLastRunSuccess("PASSED".equals(state.get().getStatus()));
                    profile.setUpdatedAt(Instant.now());
                    profiles.save(profile);
                });
                return;
            }
        });
    }

    private RunProfileEntity profile(UUID userId, UUID profileId) {
        return profiles.findByIdAndUser_Id(profileId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Run profile not found"));
    }

    private UserEntity user(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required"));
    }

    private static String targetKey(String kind, String path) {
        return kind + ":" + path;
    }

    private static String projectId(String id) {
        String normalized = id.startsWith("/") ? id.substring(1) : id;
        return normalized.substring(0, normalized.indexOf('/'));
    }

    private static String projectRelativePath(String id) {
        String normalized = id.startsWith("/") ? id.substring(1) : id;
        return "/" + normalized.substring(normalized.indexOf('/') + 1);
    }

    private static String yaml(String value) {
        return '"' + value.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    private RunProfileDto toDto(RunProfileEntity entity) {
        RunProfileDto dto = new RunProfileDto();
        dto.setId(entity.getId());
        dto.setKind(entity.getKind());
        dto.setFeatureId(entity.getFeatureId());
        dto.setEcosystemId(entity.getEcosystemId());
        dto.setPlanId(entity.getPlanId());
        dto.setTemporaryPlanId(entity.getTemporaryPlanId());
        dto.setLastRunAt(entity.getLastRunAt());
        dto.setLastRunSuccess(entity.getLastRunSuccess());
        return dto;
    }

}
