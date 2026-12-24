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

import lombok.NonNull;
import com.ecosystems.radar.feature.exception.FeatureNotFoundException;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.step.model.Attachment;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.registry.ScanStepRegistry;
import com.ecosystems.radar.feature.model.Feature;
import com.ecosystems.radar.project.ProjectRepository;
import com.ecosystems.radar.feature.model.FeatureExecutionResult;
import com.ecosystems.radar.feature.model.FeatureSource;
import com.ecosystems.radar.scenario.Scenario;
import com.ecosystems.radar.feature.model.ScenarioExecutionResult;
import com.ecosystems.radar.step.model.Step;
import com.ecosystems.radar.feature.model.StepExecutionResult;
import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.feature.model.StepImport;
import com.ecosystems.radar.feature.model.TestStatus;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
    private final ScanStepRegistry registry;

    public TestFeatureService(@NonNull FeatureParserService parser, @NonNull StepExecutorService stepExecutor, @NonNull ProjectRepository projects,
                              @NonNull ScanStepRegistry registry) {
        this.parser = parser;
        this.stepExecutor = stepExecutor;
        this.projects = projects;
        this.registry = registry;
    }

    public FeatureExecutionResult run(@NonNull String featurePath, @NonNull String branchId) {
        String projectId = projects.projectId(featurePath);
        Path file = resolveFeature(featurePath, branchId);
        if (!file.getFileName().toString().endsWith(".rfl")) {
            throw new FeatureNotFoundException("invalid feature path: " + featurePath);
        }
        return execute(projectId, featurePath, file);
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
                List<String> errorMessages = List.of();
                List<Attachment> attachments = List.of();
                String stepCrashException = null;
                if (failed) {
                    status = TestStatus.SKIPPED;
                    errorMessages = List.of("previous step failed");
                } else {
                    try {
                        StepExecutionResultData result = stepExecutor.execute(step, context, imported);
                        status = result.isSuccess() ? TestStatus.PASSED : TestStatus.FAILED;
                        errorMessages = result.getErrorMessage();
                        attachments = result.getAttachments();
                        if (!result.isSuccess()) {
                            failed = true;
                            anyFailed = true;
                        }
                    } catch (RuntimeException error) {
                        status = TestStatus.FAILED;
                        stepCrashException = crashMessage(error);
                        attachments = crashAttachments(error);
                        failed = true;
                        anyFailed = true;
                    }
                }
                stepResults.add(new StepExecutionResult(
                        step.getKeyword(), step.getText(), status,
                        elapsedMillis(stepStart), errorMessages, attachments, stepCrashException, step.getLine()));
            }

            List<StepExecutionResult> onFailResults = new ArrayList<>();
            if (failed) {
                for (Step verify : scenario.getOnFailSteps()) {
                    long verifyStart = System.nanoTime();
                    try {
                        StepExecutionResultData result = stepExecutor.execute(verify, context, imported);
                        onFailResults.add(new StepExecutionResult(
                                verify.getKeyword(), verify.getText(),
                                result.isSuccess() ? TestStatus.PASSED : TestStatus.FAILED,
                                elapsedMillis(verifyStart), result.getErrorMessage(), result.getAttachments(), null,
                                verify.getLine()));
                    } catch (RuntimeException error) {
                        onFailResults.add(new StepExecutionResult(
                                verify.getKeyword(), verify.getText(), TestStatus.FAILED,
                                elapsedMillis(verifyStart), List.of(), crashAttachments(error), crashMessage(error),
                                verify.getLine()));
                    }
                }
            }

            scenarioResults.add(new ScenarioExecutionResult(
                    scenario.getName(),
                    failed ? TestStatus.FAILED : TestStatus.PASSED,
                    elapsedMillis(scenarioStart),
                    List.copyOf(stepResults),
                    List.copyOf(onFailResults)));
        }

        String status = anyFailed ? TestStatus.FAILED
                : scenarioResults.isEmpty() ? TestStatus.SKIPPED : TestStatus.PASSED;
        return new FeatureExecutionResult(
                featurePath,
                status,
                elapsedMillis(featureStart),
                List.copyOf(scenarioResults));
    }

    private static String crashMessage(RuntimeException error) {
        String message = error.getMessage();
        if (message == null || message.isBlank()) return error.getClass().getSimpleName();
        return error.getClass().getSimpleName() + ": " + message;
    }

    private static List<Attachment> crashAttachments(RuntimeException error) {
        StringWriter trace = new StringWriter();
        error.printStackTrace(new PrintWriter(trace));
        return List.of(Attachment.text("stacktrace", "txt", trace.toString()));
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
            List<Step> allSteps = new ArrayList<>(scenario.getSteps());
            allSteps.addAll(scenario.getOnFailSteps());
            for (Step step : allSteps) {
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

    public List<Feature> catalog(@NonNull String branchId) {
        List<Feature> catalog = new ArrayList<>();
        for (String projectId : projects.projectIds(branchId)) {
            Path root = projects.projectRoot(projectId, branchId).resolve("tests/features").normalize();
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".rfl"))
                        .sorted()
                        .forEach(file -> {
                            String relative = root.relativize(file).toString().replace('\\', '/');
                            Feature feature = parser.parse(file);
                            feature.setFeatureId("/" + projectId + "/tests/features/" + relative);
                            catalog.add(feature);
                        });
            } catch (IOException e) {
                throw new TestFailureException("cannot list features: " + e.getMessage(), e);
            }
        }
        return List.copyOf(catalog);
    }

    public FeatureSource source(@NonNull String featurePath, @NonNull String branchId) {
        String projectId = projects.projectId(featurePath);
        Path file = resolveFeature(featurePath, branchId);
        try {
            return new FeatureSource(featurePath, Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new TestFailureException("cannot read feature: " + e.getMessage(), e);
        }
    }

    public FeatureSource save(@NonNull String featurePath, @NonNull String content, @NonNull String branchId) {
        String projectId = projects.projectId(featurePath);
        Path file = resolveFeature(featurePath, branchId);
        try {
            Files.writeString(file, content, StandardCharsets.UTF_8);
            return new FeatureSource(featurePath, Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new TestFailureException("cannot save feature: " + e.getMessage(), e);
        }
    }

    public void delete(@NonNull String featurePath, @NonNull String branchId) {
        Path file = resolveFeature(featurePath, branchId);
        try {
            Files.delete(file);
        } catch (IOException e) {
            throw new TestFailureException("cannot delete feature: " + e.getMessage(), e);
        }
    }

    public FeatureSource create(@NonNull String featurePath, @NonNull String content, @NonNull String branchId) {
        String projectId = projects.projectId(featurePath);
        Path file = resolveFeature(featurePath, branchId, true);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content, StandardCharsets.UTF_8);
            return new FeatureSource(featurePath, Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new TestFailureException("cannot create feature: " + e.getMessage(), e);
        }
    }

    private Path resolveFeature(String featurePath, String branchId) {
        return resolveFeature(featurePath, branchId, false);
    }

    private Path resolveFeature(String featurePath, String branchId, boolean allowCreate) {
        Path file = projects.file(featurePath, branchId);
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

    public List<String> listFeatures(@NonNull String branchId) {
        List<String> result = new ArrayList<>();
        for (String projectId : projects.projectIds(branchId)) {
            Path root = projects.projectRoot(projectId, branchId).resolve("tests/features").normalize();
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".rfl"))
                        .sorted()
                        .forEach(file -> result.add("/" + projectId + "/tests/features/" + root.relativize(file).toString().replace('\\', '/')));
            } catch (IOException e) {
                throw new TestFailureException("cannot list features: " + e.getMessage(), e);
            }
        }
        return List.copyOf(result);
    }


    private static long elapsedMillis(long start) {
        return (System.nanoTime() - start) / 1_000_000L;
    }
}
