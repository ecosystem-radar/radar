/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystems.radar.plan.repository;

import lombok.NonNull;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.plan.model.Plan;
import com.ecosystems.radar.plan.model.PlanItem;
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
public class PlanRepository {

    private final ProjectRepository projects;

    public Plan load(@NonNull String planId, @NonNull String branchId) {
        Path file = requiredPlanFile(planId, branchId);
        String projectId = projects.projectId(planId);
        String relative = projects.relativePath(planId);
        try {
            return parse(Files.readString(file), planId, projectId, relative);
        } catch (IOException e) {
            throw new TestFailureException("cannot read plan " + planId + ": " + e.getMessage(), e);
        }
    }

    public String projectId(@NonNull String planId) {
        return projects.projectId(planId);
    }

    public String source(@NonNull String planId, @NonNull String branchId) {
        Path file = requiredPlanFile(planId, branchId);
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new TestFailureException("cannot read plan " + planId + ": " + e.getMessage(), e);
        }
    }

    public String save(@NonNull String planId, @NonNull String content, @NonNull String branchId) {
        Path file = requiredPlanFile(planId, branchId);
        String projectId = projects.projectId(planId);
        String relative = projects.relativePath(planId);
        String next = content;
        parse(next, planId, projectId, relative);
        try {
            Files.writeString(file, next);
            return next;
        } catch (IOException e) {
            throw new TestFailureException("cannot save plan " + planId + ": " + e.getMessage(), e);
        }
    }

    public void delete(@NonNull String planId, @NonNull String branchId) {
        Path file = requiredPlanFile(planId, branchId);
        try {
            Files.delete(file);
        } catch (IOException e) {
            throw new TestFailureException("cannot delete plan " + planId + ": " + e.getMessage(), e);
        }
    }

    public String create(@NonNull String planId, @NonNull String content, @NonNull String branchId) {
        Path file = planFile(planId, branchId);
        String projectId = projects.projectId(planId);
        String relative = projects.relativePath(planId);
        if (Files.exists(file)) {
            throw new TestFailureException("plan already exists: " + planId);
        }
        String next = content;
        parse(next, planId, projectId, relative);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, next);
            return next;
        } catch (IOException e) {
            throw new TestFailureException("cannot create plan " + planId + ": " + e.getMessage(), e);
        }
    }

    private Path planFile(String planId, String branchId) {
        Path file = projects.file(planId, branchId);
        if (!file.getFileName().toString().endsWith(".yaml")) {
            throw new TestFailureException("invalid plan path: " + file);
        }
        return file;
    }

    private Path requiredPlanFile(String planId, String branchId) {
        Path file = planFile(planId, branchId);
        if (!Files.isRegularFile(file)) {
            throw new TestFailureException("plan not found: " + planId);
        }
        return file;
    }

    @SuppressWarnings("unchecked")
    private Plan parse(String content, String planId, String projectId, String relativePath) {
        Object value = new Yaml().load(content);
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
        List<PlanItem> features = new ArrayList<>();
        for (Object raw : list) {
            if (!(raw instanceof Map<?, ?> item)) {
                throw new TestFailureException("invalid plan feature entry: " + relativePath);
            }
            String feature = text(item.get("feature"), "feature", relativePath);
            String ecosystem = text(item.get("ecosystem"), "ecosystem", relativePath);
            String featureId = canonical(projectId, feature, "feature", relativePath);
            String ecosystemId = canonical(projectId, ecosystem, "ecosystem", relativePath);
            features.add(new PlanItem(featureId, ecosystemId));
        }
        return new Plan(planId, projectId, name, displayName, description, List.copyOf(features));
    }

    public boolean exists(@NonNull String planId, @NonNull String branchId) {
        try {
            requiredPlanFile(planId, branchId);
            return true;
        } catch (TestFailureException error) {
            return false;
        }
    }

    public List<Plan> list(@NonNull String branchId) {
        List<Plan> plans = new ArrayList<>();
        for (String projectId : projects.projectIds(branchId)) {
            Path root = projects.projectRoot(projectId, branchId).resolve("tests/plans").normalize();
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".yaml"))
                        .sorted()
                        .forEach(path -> {
                            String relative = root.relativize(path).toString().replace('\\', '/');
                            if (relative.contains("/tmp/") || relative.endsWith("-tmp-plan.yaml")) return;
                            String planId = "/" + projectId + "/tests/plans/" + relative;
                            plans.add(load(planId, branchId));
                        });
            } catch (IOException e) {
                throw new TestFailureException("cannot list plans: " + e.getMessage(), e);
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
