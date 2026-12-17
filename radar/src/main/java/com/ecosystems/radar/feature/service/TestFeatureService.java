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

package com.ecosystems.radar.feature.service;

import com.ecosystems.radar.BuiltinProject;

import com.ecosystems.radar.feature.exception.FeatureNotFoundException;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.ecosystems.radar.scansteps.model.StepDefinition;
import com.ecosystems.radar.scansteps.registry.ScanStepRegistry;
import com.ecosystems.radar.scansteps.repository.TestStepResourcesRepository;
import com.ecosystems.radar.feature.model.Feature;
import com.ecosystems.radar.project.ProjectRepository;
import com.ecosystems.radar.feature.model.FeatureExecutionResult;
import com.ecosystems.radar.feature.model.FeatureSource;
import com.ecosystems.radar.feature.model.FeatureSummary;
import com.ecosystems.radar.feature.model.Scenario;
import com.ecosystems.radar.feature.model.ScenarioExecutionResult;
import com.ecosystems.radar.feature.model.ScenarioSummary;
import com.ecosystems.radar.feature.model.Step;
import com.ecosystems.radar.feature.model.StepExecutionResult;
import com.ecosystems.radar.feature.model.StepSummary;
import com.ecosystems.radar.feature.model.StepImport;
import com.ecosystems.radar.feature.model.TestStatus;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

@Component
public class TestFeatureService {

    private final FeatureParserService parser;
    private final StepExecutorService stepExecutor;
    private final ProjectRepository projects;
    private final TestStepResourcesRepository resources;
    private final ScanStepRegistry registry;

    public TestFeatureService(FeatureParserService parser, StepExecutorService stepExecutor, ProjectRepository projects,
                              TestStepResourcesRepository resources, ScanStepRegistry registry) {
        this.parser = parser;
        this.stepExecutor = stepExecutor;
        this.projects = projects;
        this.resources = resources;
        this.registry = registry;
    }

    public FeatureExecutionResult run(String featurePath) {
        String projectId = projects.projectId(featurePath);
        Path file = resolveFeature(featurePath);
        if (!file.getFileName().toString().endsWith(".rfl")) {
            throw new FeatureNotFoundException("invalid feature path: " + featurePath);
        }

        resources.setTestsRoot(projects.projectRoot(projectId).resolve("tests"));
        try {
            return execute(projectId, featurePath, file);
        } finally {
            resources.clearTestsRoot();
        }
    }

    private FeatureExecutionResult execute(String projectId, String featurePath, Path file) {
        long featureStart = System.nanoTime();
        Feature feature = parser.parse(file);
        Set<String> imported = validateImports(feature);
        validateSteps(feature, imported);
        List<ScenarioExecutionResult> scenarioResults = new ArrayList<>();
        boolean anyFailed = false;

        for (Scenario scenario : feature.getScenarios()) {
            long scenarioStart = System.nanoTime();
            ScanContext context = new ScanContext();
            List<StepExecutionResult> stepResults = new ArrayList<>();
            boolean failed = false;

            for (Step step : scenario.getSteps()) {
                long stepStart = System.nanoTime();
                String status;
                String error = null;
                if (failed) {
                    status = TestStatus.SKIPPED;
                    error = "previous step failed";
                } else {
                    try {
                        stepExecutor.execute(step, context, imported);
                        status = TestStatus.PASSED;
                    } catch (RuntimeException e) {
                        status = TestStatus.FAILED;
                        error = e.getMessage();
                        failed = true;
                        anyFailed = true;
                    }
                }
                stepResults.add(new StepExecutionResult(
                        step.getKeyword(), step.getText(), status,
                        elapsedMillis(stepStart), error));
            }

            scenarioResults.add(new ScenarioExecutionResult(
                    scenario.getName(),
                    failed ? TestStatus.FAILED : TestStatus.PASSED,
                    elapsedMillis(scenarioStart),
                    List.copyOf(stepResults)));
        }

        String status = anyFailed ? TestStatus.FAILED
                : scenarioResults.isEmpty() ? TestStatus.SKIPPED : TestStatus.PASSED;
        return new FeatureExecutionResult(
                featurePath,
                status,
                elapsedMillis(featureStart),
                List.copyOf(scenarioResults));
    }

    private Set<String> validateImports(Feature feature) {
        Set<String> imported = new LinkedHashSet<>();
        for (StepImport stepImport : feature.getImports()) {
            if (!registry.hasStep(stepImport.getPackageName(), stepImport.getVersion())) {
                throw new TestFailureException("unknown step import: " + stepImport.asText());
            }
            imported.add(stepImport.key());
        }
        return imported;
    }

    private void validateSteps(Feature feature, Set<String> imported) {
        for (Scenario scenario : feature.getScenarios()) {
            for (Step step : scenario.getSteps()) {
                if (registry.match(step.getText(), imported).isPresent()) {
                    continue;
                }
                StepDefinition definition = registry.definitionFor(step.getText()).orElse(null);
                if (definition != null) {
                    throw new TestFailureException("step not imported: " + step.getKeyword() + " " + step.getText()
                            + " (add import " + definition.getPackageName() + "@" + definition.getVersion() + ")");
                }
                throw new TestFailureException("undefined step: " + step.getKeyword() + " " + step.getText());
            }
        }
    }

    public List<FeatureSummary> catalog() {
        List<FeatureSummary> catalog = new ArrayList<>();
        for (String projectId : projects.projectIds()) {
            Path root = projects.projectRoot(projectId).resolve("tests/features").normalize();
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".rfl"))
                        .sorted()
                        .forEach(file -> {
                            String relative = root.relativize(file).toString().replace('\\', '/');
                            Feature feature = parser.parse(file);
                            List<ScenarioSummary> scenarios = feature.getScenarios().stream()
                                    .map(scenario -> new ScenarioSummary(
                                            scenario.getName(),
                                            scenario.getSteps().size(),
                                            scenario.getSteps().stream()
                                                    .map(step -> new StepSummary(step.getKeyword(), step.getText()))
                                                    .toList()))
                                    .toList();
                            catalog.add(new FeatureSummary("/" + projectId + "/tests/features/" + relative,
                                    feature.getName(), feature.getDescription(), scenarios, sha256(file)));
                        });
            } catch (IOException e) {
                throw new TestFailureException("cannot list features: " + e.getMessage());
            }
        }
        return List.copyOf(catalog);
    }

    private static String sha256(Path path) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(Files.readAllBytes(path)));
        } catch (IOException | java.security.NoSuchAlgorithmException error) {
            return "";
        }
    }

    public FeatureSource source(String featurePath) {
        String projectId = projects.projectId(featurePath);
        Path file = resolveFeature(featurePath);
        try {
            return new FeatureSource(featurePath, Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new TestFailureException("cannot read feature: " + e.getMessage());
        }
    }

    public FeatureSource save(String featurePath, String content) {
        String projectId = projects.projectId(featurePath);
        Path file = resolveFeature(featurePath);
        try {
            Files.writeString(file, content, StandardCharsets.UTF_8);
            return new FeatureSource(featurePath, Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new TestFailureException("cannot save feature: " + e.getMessage());
        }
    }

    public void delete(String featurePath) {
        Path file = resolveFeature(featurePath);
        try {
            Files.delete(file);
        } catch (IOException e) {
            throw new TestFailureException("cannot delete feature: " + e.getMessage());
        }
    }

    public FeatureSource create(String featurePath, String content) {
        String projectId = projects.projectId(featurePath);
        Path file = resolveFeature(featurePath, true);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content, StandardCharsets.UTF_8);
            return new FeatureSource(featurePath, Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new TestFailureException("cannot create feature: " + e.getMessage());
        }
    }

    private Path resolveFeature(String featurePath) {
        return resolveFeature(featurePath, false);
    }

    private Path resolveFeature(String featurePath, boolean allowCreate) {
        Path file = projects.file(featurePath);
        if (!file.getFileName().toString().endsWith(".rfl")) {
            throw new FeatureNotFoundException("invalid feature path: " + featurePath);
        }
        if (!allowCreate && !Files.isRegularFile(file)) {
            throw new FeatureNotFoundException("feature not found: " + featurePath);
        }
        if (allowCreate && Files.exists(file)) {
            throw new TestFailureException("feature already exists: " + featurePath);
        }
        return file;
    }

    public List<String> listFeatures() {
        List<String> result = new ArrayList<>();
        for (String projectId : projects.projectIds()) {
            Path root = projects.projectRoot(projectId).resolve("tests/features").normalize();
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".rfl"))
                        .sorted()
                        .forEach(file -> result.add("/" + projectId + "/tests/features/" + root.relativize(file).toString().replace('\\', '/')));
            } catch (IOException e) {
                throw new TestFailureException("cannot list features: " + e.getMessage());
            }
        }
        return List.copyOf(result);
    }


    private static long elapsedMillis(long start) {
        return (System.nanoTime() - start) / 1_000_000L;
    }
}
