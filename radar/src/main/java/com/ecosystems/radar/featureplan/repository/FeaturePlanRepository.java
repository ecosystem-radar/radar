/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystems.radar.featureplan.repository;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.featureplan.model.FeaturePlan;
import com.ecosystems.radar.featureplan.model.FeaturePlanItem;
import com.ecosystems.radar.featureplan.model.FeaturePlanSummary;
import com.ecosystems.radar.project.ProjectRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.yaml.snakeyaml.Yaml;

@Repository
@RequiredArgsConstructor
public class FeaturePlanRepository {

    private final ProjectRepository projects;
    private final Yaml yaml = new Yaml();

    public FeaturePlan load(String planId) {
        Path file = requiredPlanFile(planId);
        String projectId = projects.projectId(planId);
        String relative = projects.relativePath(planId);
        try {
            return parse(Files.readString(file), projectId, relative);
        } catch (IOException e) {
            throw new TestFailureException("cannot read plan " + planId + ": " + e.getMessage());
        }
    }

    public String projectId(String planId) {
        return projects.projectId(planId);
    }

    public String source(String planId) {
        Path file = requiredPlanFile(planId);
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new TestFailureException("cannot read plan " + planId + ": " + e.getMessage());
        }
    }

    public String save(String planId, String content) {
        Path file = requiredPlanFile(planId);
        String projectId = projects.projectId(planId);
        String relative = projects.relativePath(planId);
        String next = content;
        parse(next, projectId, relative);
        try {
            Files.writeString(file, next);
            return next;
        } catch (IOException e) {
            throw new TestFailureException("cannot save plan " + planId + ": " + e.getMessage());
        }
    }

    public void delete(String planId) {
        Path file = requiredPlanFile(planId);
        try {
            Files.delete(file);
        } catch (IOException e) {
            throw new TestFailureException("cannot delete plan " + planId + ": " + e.getMessage());
        }
    }

    public String create(String planId, String content) {
        Path file = planFile(planId);
        String projectId = projects.projectId(planId);
        String relative = projects.relativePath(planId);
        if (Files.exists(file)) {
            throw new TestFailureException("plan already exists: " + planId);
        }
        String next = content;
        parse(next, projectId, relative);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, next);
            return next;
        } catch (IOException e) {
            throw new TestFailureException("cannot create plan " + planId + ": " + e.getMessage());
        }
    }

    private Path planFile(String planId) {
        Path file = projects.file(planId);
        if (!file.getFileName().toString().endsWith(".yaml")) {
            throw new TestFailureException("invalid plan path: " + file);
        }
        return file;
    }

    private Path requiredPlanFile(String planId) {
        Path file = planFile(planId);
        if (!Files.isRegularFile(file)) {
            throw new TestFailureException("plan not found: " + planId);
        }
        return file;
    }

    @SuppressWarnings("unchecked")
    private FeaturePlan parse(String content, String projectId, String relativePath) {
        Object value = yaml.load(content);
        if (!(value instanceof Map<?, ?> document)) {
            throw new TestFailureException("plan must be a YAML mapping: " + relativePath);
        }
        String name = String.valueOf(document.get("name"));
        String displayName = document.get("displayName") == null
                ? name : String.valueOf(document.get("displayName"));
        String description = document.get("description") == null
                ? "" : String.valueOf(document.get("description"));
        Object rawFeatures = document.get("features");
        if (!(rawFeatures instanceof List<?> list)) {
            throw new TestFailureException("plan features must be a list: " + relativePath);
        }
        List<FeaturePlanItem> features = new ArrayList<>();
        for (Object raw : list) {
            if (!(raw instanceof Map<?, ?> item)) {
                throw new TestFailureException("invalid plan feature entry: " + relativePath);
            }
            String feature = text(item.get("feature"), "feature", relativePath);
            String ecosystem = text(item.get("ecosystem"), "ecosystem", relativePath);
            String featureId = canonical(projectId, feature, "feature", relativePath);
            String ecosystemId = canonical(projectId, ecosystem, "ecosystem", relativePath);
            features.add(new FeaturePlanItem(featureId, ecosystemId));
        }
        return new FeaturePlan(projectId, name, displayName, description, List.copyOf(features));
    }

    public boolean exists(String planId) {
        try {
            requiredPlanFile(planId);
            return true;
        } catch (TestFailureException error) {
            return false;
        }
    }

    public List<FeaturePlanSummary> list() {
        List<FeaturePlanSummary> plans = new ArrayList<>();
        for (String projectId : projects.projectIds()) {
            Path root = projects.projectRoot(projectId).resolve("tests/plans").normalize();
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".yaml"))
                        .sorted()
                        .forEach(path -> {
                            String relative = root.relativize(path).toString().replace('\\', '/');
                            if (relative.contains("/tmp/") || relative.endsWith("-tmp-plan.yaml")) return;
                            String planId = "/" + projectId + "/tests/plans/" + relative;
                            FeaturePlan plan = load(planId);
                            plans.add(new FeaturePlanSummary(projectId, planId,
                                    plan.getName(), plan.getDisplayName(), plan.getDescription(), plan.getFeatures()));
                        });
            } catch (IOException e) {
                throw new TestFailureException("cannot list plans: " + e.getMessage());
            }
        }
        return List.copyOf(plans);
    }

    private static String canonical(String projectId, String value, String field, String path) {
        if (!value.startsWith("/") || value.startsWith("/" + projectId + "/")) {
            throw new TestFailureException("plan " + path + " must use a project-relative " + field + ": " + value);
        }
        return "/" + projectId + value;
    }

    private static String text(Object value, String field, String path) {
        if (value == null || String.valueOf(value).isBlank()) {
            throw new TestFailureException("plan " + path + " is missing " + field);
        }
        return String.valueOf(value);
    }

}
