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

import com.ecosystems.radar.ProjectPathService;
import com.ecosystems.radar.feature.exception.FeatureNotFoundException;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.ecosystems.radar.scansteps.model.StepDefinition;
import com.ecosystems.radar.scansteps.registry.ScanStepRegistry;
import com.ecosystems.radar.scansteps.repository.TestStepResourcesRepository;
import com.ecosystems.radar.feature.model.Feature;
import com.ecosystems.radar.feature.model.FeatureResult;
import com.ecosystems.radar.feature.model.FeatureRunState;
import com.ecosystems.radar.feature.model.FeatureSource;
import com.ecosystems.radar.feature.model.FeatureSummary;
import com.ecosystems.radar.feature.model.Scenario;
import com.ecosystems.radar.feature.model.ScenarioResult;
import com.ecosystems.radar.feature.model.ScenarioSummary;
import com.ecosystems.radar.feature.model.Step;
import com.ecosystems.radar.feature.model.StepResult;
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
    private final ProjectPathService paths;
    private final TestStepResourcesRepository resources;
    private final ScanStepRegistry registry;
    private final FeatureRunRegistry runs;

    public TestFeatureService(FeatureParserService parser, StepExecutorService stepExecutor, ProjectPathService paths,
                              TestStepResourcesRepository resources, ScanStepRegistry registry,
                              FeatureRunRegistry runs) {
        this.parser = parser;
        this.stepExecutor = stepExecutor;
        this.paths = paths;
        this.resources = resources;
        this.registry = registry;
        this.runs = runs;
    }

    public FeatureResult run(String featurePath) {
        ProjectPathService.ResolvedPath resolved = paths.resolve(featurePath, "radar-project");
        Path root = paths.testsRoot(resolved.getProjectId()).resolve("features").normalize();
        Path file = root.resolve(resolved.getRelativePath()).normalize();
        if (!file.startsWith(root) || file.equals(root)
                || !file.getFileName().toString().endsWith(".rfl")) {
            throw new FeatureNotFoundException("invalid feature path: " + featurePath);
        }
        if (!Files.isRegularFile(file)) {
            throw new FeatureNotFoundException("feature not found: " + featurePath);
        }

        FeatureRunState run = runs.start(featurePath);
        resources.setTestsRoot(paths.testsRoot(resolved.getProjectId()));
        try {
            FeatureResult result = execute(resolved.getProjectId(), resolved.getRelativePath(), file, run.getId());
            runs.finish(run.getId(), result);
            return result;
        } catch (RuntimeException error) {
            runs.fail(run.getId(), error);
            throw error;
        } finally {
            resources.clearTestsRoot();
        }
    }

    private FeatureResult execute(String projectId, String featurePath, Path file, String runId) {
        long featureStart = System.nanoTime();
        Feature feature = parser.parse(file);
        Set<String> imported = validateImports(feature);
        validateSteps(feature, imported);
        runs.prepare(runId, feature.getScenarios().size());
        List<ScenarioResult> scenarioResults = new ArrayList<>();
        boolean anyFailed = false;

        for (Scenario scenario : feature.getScenarios()) {
            runs.scenarioStarted(runId, scenario.getName());
            long scenarioStart = System.nanoTime();
            ScanContext context = new ScanContext();
            List<StepResult> stepResults = new ArrayList<>();
            boolean failed = false;

            for (Step step : scenario.getSteps()) {
                runs.stepStarted(runId, step.getKeyword(), step.getText());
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
                stepResults.add(new StepResult(
                        step.getKeyword(), step.getText(), status,
                        elapsedMillis(stepStart), error));
                runs.stepFinished(runId, step.getKeyword(), step.getText(), status, error);
            }

            scenarioResults.add(new ScenarioResult(
                    scenario.getName(),
                    failed ? TestStatus.FAILED : TestStatus.PASSED,
                    elapsedMillis(scenarioStart),
                    List.copyOf(stepResults)));
            runs.scenarioFinished(runId);
        }

        String status = anyFailed ? TestStatus.FAILED
                : scenarioResults.isEmpty() ? TestStatus.SKIPPED : TestStatus.PASSED;
        return new FeatureResult(
                projectId,
                projectId + "/" + featurePath,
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
        for (ProjectPathService.ResolvedPath resolved : paths.all("features", ".rfl")) {
            String featurePath = resolved.path();
            Path root = paths.testsRoot(resolved.getProjectId()).resolve("features").normalize();
            Feature feature = parser.parse(root.resolve(resolved.getRelativePath()).normalize());
            List<ScenarioSummary> scenarios = feature.getScenarios().stream()
                    .map(scenario -> new ScenarioSummary(
                            scenario.getName(),
                            scenario.getSteps().size(),
                            scenario.getSteps().stream()
                                    .map(step -> new StepSummary(step.getKeyword(), step.getText()))
                                    .toList()))
                    .toList();
            Path featureFile = root.resolve(resolved.getRelativePath()).normalize();
            catalog.add(new FeatureSummary(resolved.getProjectId(), resolved.path(),
                    feature.getName(), feature.getDescription(), scenarios, sha256(featureFile)));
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

    public List<String> listResources() {
        Path root = paths.testsRoot("radar-project").resolve("resources").toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile)
                    .map(path -> root.relativize(path).toString().replace('\\', '/'))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new TestFailureException("cannot list resources: " + e.getMessage());
        }
    }

    public FeatureSource source(String featurePath) {
        ProjectPathService.ResolvedPath resolved = paths.resolve(featurePath, "radar-project");
        Path file = resolveFeature(resolved);
        try {
            return new FeatureSource(resolved.getProjectId(), resolved.path(),
                    Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new TestFailureException("cannot read feature: " + e.getMessage());
        }
    }

    public FeatureSource save(String featurePath, String content) {
        ProjectPathService.ResolvedPath resolved = paths.resolve(featurePath, "radar-project");
        Path file = resolveFeature(resolved);
        try {
            Files.writeString(file, content == null ? "" : content, StandardCharsets.UTF_8);
            return new FeatureSource(resolved.getProjectId(), resolved.path(),
                    Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new TestFailureException("cannot save feature: " + e.getMessage());
        }
    }

    public void delete(String featurePath) {
        Path file = resolveFeature(paths.resolve(featurePath, "radar-project"));
        try {
            Files.delete(file);
        } catch (IOException e) {
            throw new TestFailureException("cannot delete feature: " + e.getMessage());
        }
    }

    public FeatureSource create(String featurePath, String content) {
        ProjectPathService.ResolvedPath resolved = paths.resolve(featurePath, "radar-project");
        Path file = resolveFeature(resolved, true);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content == null ? "" : content, StandardCharsets.UTF_8);
            return new FeatureSource(resolved.getProjectId(), resolved.path(),
                    Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new TestFailureException("cannot create feature: " + e.getMessage());
        }
    }

    private Path resolveFeature(ProjectPathService.ResolvedPath resolved) {
        return resolveFeature(resolved, false);
    }

    private Path resolveFeature(ProjectPathService.ResolvedPath resolved, boolean allowCreate) {
        Path root = paths.testsRoot(resolved.getProjectId()).resolve("features").normalize();
        Path file = root.resolve(resolved.getRelativePath()).normalize();
        if (!file.startsWith(root) || file.equals(root)
                || !file.getFileName().toString().endsWith(".rfl")) {
            throw new FeatureNotFoundException("invalid feature path: " + resolved.path());
        }
        if (!allowCreate && !Files.isRegularFile(file)) {
            throw new FeatureNotFoundException("feature not found: " + resolved.path());
        }
        if (allowCreate && Files.exists(file)) {
            throw new TestFailureException("feature already exists: " + resolved.path());
        }
        return file;
    }

    public List<String> listFeatures() {
        return paths.all("features", ".rfl").stream().map(ProjectPathService.ResolvedPath::path).toList();
    }


    private static long elapsedMillis(long start) {
        return (System.nanoTime() - start) / 1_000_000L;
    }
}
