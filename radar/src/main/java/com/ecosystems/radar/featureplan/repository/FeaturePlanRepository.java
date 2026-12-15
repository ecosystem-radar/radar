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

package com.ecosystems.radar.featureplan.repository;

import com.ecosystems.radar.BuiltinProject;

import com.ecosystems.radar.ProjectPathService;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.featureplan.model.FeaturePlan;
import com.ecosystems.radar.featureplan.model.FeaturePlanItem;
import com.ecosystems.radar.featureplan.model.FeaturePlanSummary;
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

    private final ProjectPathService paths;
    private final Yaml yaml = new Yaml();

    @SuppressWarnings("unchecked")
    public FeaturePlan load(String relativePath) {
        ProjectPathService.ResolvedPath resolved = paths.resolve(relativePath);
        Path file = sourceFile(resolved);
        try {
            return parse(Files.readString(file), resolved.getProjectId(), resolved.getWorkspace(), resolved.getRelativePath());
        } catch (IOException e) {
            throw new TestFailureException("cannot read plan " + relativePath + ": " + e.getMessage());
        }
    }

    public String projectId(String relativePath) {
        return paths.resolve(relativePath).getProjectId();
    }

    public String source(String relativePath) {
        Path file = sourceFile(paths.resolve(relativePath));
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new TestFailureException("cannot read plan " + relativePath + ": " + e.getMessage());
        }
    }

    public String save(String relativePath, String content) {
        ProjectPathService.ResolvedPath resolved = paths.resolve(relativePath);
        Path file = sourceFile(resolved);
        String next = content == null ? "" : content;
        parse(next, resolved.getProjectId(), resolved.getWorkspace(), resolved.getRelativePath());
        try {
            Files.writeString(file, next);
            return next;
        } catch (IOException e) {
            throw new TestFailureException("cannot save plan " + relativePath + ": " + e.getMessage());
        }
    }

    public void delete(String relativePath) {
        Path file = sourceFile(paths.resolve(relativePath));
        try {
            Files.delete(file);
        } catch (IOException e) {
            throw new TestFailureException("cannot delete plan " + relativePath + ": " + e.getMessage());
        }
    }

    public String create(String relativePath, String content) {
        ProjectPathService.ResolvedPath resolved = paths.resolve(relativePath);
        Path root = paths.testsRoot(resolved).resolve("plans").normalize();
        Path file = root.resolve(resolved.getRelativePath()).normalize();
        if (!file.startsWith(root) || file.equals(root)
                || !file.getFileName().toString().endsWith(".yaml")) {
            throw new TestFailureException("invalid plan path: " + resolved.path());
        }
        if (Files.exists(file)) {
            throw new TestFailureException("plan already exists: " + resolved.path());
        }
        String next = content == null ? "" : content;
        parse(next, resolved.getProjectId(), resolved.getWorkspace(), resolved.getRelativePath());
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, next);
            return next;
        } catch (IOException e) {
            throw new TestFailureException("cannot create plan " + relativePath + ": " + e.getMessage());
        }
    }

    private Path sourceFile(ProjectPathService.ResolvedPath resolved) {
        Path root = paths.testsRoot(resolved).resolve("plans").normalize();
        Path file = root.resolve(resolved.getRelativePath()).normalize();
        if (!file.startsWith(root) || file.equals(root)
                || !file.getFileName().toString().endsWith(".yaml")) {
            throw new TestFailureException("invalid plan path: " + resolved.path());
        }
        if (!Files.isRegularFile(file)) {
            throw new TestFailureException("plan not found: " + resolved.path());
        }
        return file;
    }

    @SuppressWarnings("unchecked")
    private FeaturePlan parse(String content, String projectId, String workspace, String relativePath) {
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
            String prefix = projectId + "/" + (workspace == null || workspace.isBlank() ? "" : workspace + "/");
            String featureId = feature.startsWith(projectId + "/") ? feature : prefix + feature;
            String ecosystemId = ecosystem.startsWith(projectId + "/") ? ecosystem : prefix + ecosystem;
            features.add(new FeaturePlanItem(featureId, ecosystemId));
        }
        return new FeaturePlan(projectId, workspace, name, displayName, description, List.copyOf(features));
    }

    public boolean exists(String relativePath) {
        try {
            sourceFile(paths.resolve(relativePath));
            return true;
        } catch (TestFailureException error) {
            return false;
        }
    }

    public List<FeaturePlanSummary> list() {
        List<FeaturePlanSummary> plans = new ArrayList<>();
        for (ProjectPathService.ResolvedPath resolved : paths.all("plans", ".yaml")) {
            String path = resolved.getRelativePath();
            if (path.contains("/tmp/") || path.endsWith("-tmp-plan.yaml")) {
                continue;
            }
            FeaturePlan plan = load(resolved.path());
            plans.add(new FeaturePlanSummary(resolved.getProjectId(), resolved.path(),
                    plan.getName(), plan.getDisplayName(), plan.getDescription(), plan.getFeatures()));
        }
        return List.copyOf(plans);
    }

    private static String text(Object value, String field, String path) {
        if (value == null || String.valueOf(value).isBlank()) {
            throw new TestFailureException("plan " + path + " is missing " + field);
        }
        return String.valueOf(value);
    }
}
