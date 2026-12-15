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
        PlanPath path = planPath(planId);
        try {
            return parse(Files.readString(path.file()), path.projectId(), path.relativePath());
        } catch (IOException e) {
            throw new TestFailureException("cannot read plan " + planId + ": " + e.getMessage());
        }
    }

    public String projectId(String planId) {
        return projects.projectId(planId);
    }

    public String source(String planId) {
        Path file = planPath(planId).file();
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new TestFailureException("cannot read plan " + planId + ": " + e.getMessage());
        }
    }

    public String save(String planId, String content) {
        PlanPath path = planPath(planId);
        String next = content;
        parse(next, path.projectId(), path.relativePath());
        try {
            Files.writeString(path.file(), next);
            return next;
        } catch (IOException e) {
            throw new TestFailureException("cannot save plan " + planId + ": " + e.getMessage());
        }
    }

    public void delete(String planId) {
        Path file = planPath(planId).file();
        try {
            Files.delete(file);
        } catch (IOException e) {
            throw new TestFailureException("cannot delete plan " + planId + ": " + e.getMessage());
        }
    }

    public String create(String planId, String content) {
        PlanPath path = resolvePath(planId);
        if (Files.exists(path.file())) {
            throw new TestFailureException("plan already exists: " + planId);
        }
        String next = content;
        parse(next, path.projectId(), path.relativePath());
        try {
            Files.createDirectories(path.file().getParent());
            Files.writeString(path.file(), next);
            return next;
        } catch (IOException e) {
            throw new TestFailureException("cannot create plan " + planId + ": " + e.getMessage());
        }
    }

    private PlanPath planPath(String planId) {
        PlanPath path = resolvePath(planId);
        if (!Files.isRegularFile(path.file())) {
            throw new TestFailureException("plan not found: " + planId);
        }
        return path;
    }

    private PlanPath resolvePath(String planId) {
        String projectId = projects.projectId(planId);
        String relative = projects.relativePath(planId);
        Path root = projects.projectRoot(projectId).resolve("tests/plans").normalize();
        Path file = root.resolve(relative).normalize();
        validate(file, root);
        return new PlanPath(projectId, relative, root, file);
    }

    private static void validate(Path file, Path root) {
        if (!file.startsWith(root) || file.equals(root)
                || !file.getFileName().toString().endsWith(".yaml")) {
            throw new TestFailureException("invalid plan path: " + file);
        }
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
            String featureId = feature.startsWith(projectId + "/") ? feature : projectId + "/" + feature;
            String ecosystemId = ecosystem.startsWith(projectId + "/") ? ecosystem : projectId + "/" + ecosystem;
            features.add(new FeaturePlanItem(featureId, ecosystemId));
        }
        return new FeaturePlan(projectId, name, displayName, description, List.copyOf(features));
    }

    public boolean exists(String planId) {
        try {
            planPath(planId);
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
                            String planId = projectId + "/" + relative;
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

    private static String text(Object value, String field, String path) {
        if (value == null || String.valueOf(value).isBlank()) {
            throw new TestFailureException("plan " + path + " is missing " + field);
        }
        return String.valueOf(value);
    }

    private static class PlanPath {
        private final String projectId;
        private final String relativePath;
        private final Path root;
        private final Path file;

        private PlanPath(String projectId, String relativePath, Path root, Path file) {
            this.projectId = projectId;
            this.relativePath = relativePath;
            this.root = root;
            this.file = file;
        }

        String projectId() { return projectId; }
        String relativePath() { return relativePath; }
        Path root() { return root; }
        Path file() { return file; }
    }
}
