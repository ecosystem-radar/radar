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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.feature.model.Feature;
import com.ecosystems.radar.scenario.Scenario;
import com.ecosystems.radar.feature.model.StepImport;
import com.ecosystems.radar.step.model.Step;
import org.springframework.stereotype.Component;

/**
 * Minimal parser for radar scenario files: Feature/Scenario/Given/When/Then/And/But,
 * with optional {@code On fail:} diagnostic blocks using {@code Verify} steps.
 */
@Component
public class FeatureParserService {

    private static final Pattern STEP = Pattern.compile(
            "^(Given|When|Then|And|But)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern VERIFY = Pattern.compile(
            "^Verify\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern IMPORT = Pattern.compile(
            "^import\\s+([A-Za-z0-9._-]+)@([A-Za-z0-9._-]+)$");

    public Feature parse(@NonNull Path file) {
        List<String> rawLines;
        try {
            rawLines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new TestFailureException("cannot read feature " + file + ": " + e.getMessage(), e);
        }

        Map<String, String> aliases = new LinkedHashMap<>();
        List<String> lines = new ArrayList<>();
        List<Integer> lineNumbers = new ArrayList<>();
        List<StepImport> imports = new ArrayList<>();
        boolean seenFeature = false;
        int aliasIndent = -1;
        String runtime = null;
        for (int lineIndex = 0; lineIndex < rawLines.size(); lineIndex++) {
            String raw = rawLines.get(lineIndex);
            int sourceLine = lineIndex + 1;
            int indent = raw.length() - raw.stripLeading().length();
            String line = raw.trim();
            if (line.startsWith("Feature:")) {
                seenFeature = true;
            }
            if (line.startsWith("runtime:") || line.startsWith("Runtime:")) {
                if (seenFeature) {
                    throw new TestFailureException("runtime must appear before Feature in " + file);
                }
                runtime = unquote(line.substring(line.indexOf(':') + 1).trim());
                if (runtime.isBlank()) {
                    throw new TestFailureException("runtime image is empty in " + file);
                }
                continue;
            }
            if (line.startsWith("import ") || line.equals("import")) {
                if (seenFeature) {
                    throw new TestFailureException("imports must appear before Feature in " + file + ": " + line);
                }
                Matcher importMatcher = IMPORT.matcher(line);
                if (!importMatcher.matches()) {
                    throw new TestFailureException(
                            "invalid step import in " + file + " (expected import package@version): " + line);
                }
                String packageName = importMatcher.group(1);
                String version = importMatcher.group(2);
                for (StepImport existing : imports) {
                    if (existing.getPackageName().equals(packageName)
                            && existing.getVersion().equals(version)) {
                        throw new TestFailureException("duplicate step import in " + file + ": " + packageName
                                + "@" + version);
                    }
                }
                imports.add(new StepImport(packageName, version));
                continue;
            }
            if (aliasIndent < 0 && line.equalsIgnoreCase("Aliases:")) {
                aliasIndent = indent;
                continue;
            }
            if (aliasIndent >= 0) {
                if (line.isEmpty()) {
                    aliasIndent = -1;
                    continue;
                }
                boolean section = line.equalsIgnoreCase("Before every scenario:")
                        || line.equalsIgnoreCase("Background:")
                        || line.equalsIgnoreCase("On fail:")
                        || line.startsWith("Scenario:")
                        || line.startsWith("Feature:")
                        || STEP.matcher(line).matches()
                        || VERIFY.matcher(line).matches();
                if (section) {
                    aliasIndent = -1;
                } else {
                    if (indent >= aliasIndent) {
                        int colon = line.indexOf(':');
                        if (colon <= 0) {
                            throw new TestFailureException("invalid alias in " + file + ": " + line);
                        }
                        String key = line.substring(0, colon).trim();
                        String value = unquote(line.substring(colon + 1).trim());
                        if (key.isEmpty() || value.isEmpty()) {
                            throw new TestFailureException("invalid alias in " + file + ": " + line);
                        }
                        aliases.put(key, value);
                        continue;
                    }
                    aliasIndent = -1;
                }
            }
            lines.add(raw);
            lineNumbers.add(sourceLine);
        }
        List<String> aliasNames = new ArrayList<>(aliases.keySet());
        aliasNames.sort(Comparator.comparingInt(String::length).reversed());
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            for (String alias : aliasNames) {
                line = line.replace("$" + alias, aliases.get(alias));
            }
            lines.set(i, line);
        }

        String featureName = file.getFileName().toString();
        List<String> featureDescription = new ArrayList<>();
        boolean inFeatureDescription = false;
        List<Scenario> scenarios = new ArrayList<>();
        String currentScenario = null;
        List<Step> backgroundSteps = new ArrayList<>();
        List<Step> currentSteps = new ArrayList<>();
        List<Step> currentOnFailSteps = new ArrayList<>();
        int currentStepIndent = -1;
        int currentOnFailStepIndent = -1;
        boolean inBackground = false;
        boolean inOnFail = false;

        for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            String raw = lines.get(lineIndex);
            int sourceLine = lineNumbers.get(lineIndex);
            int indent = raw.length() - raw.stripLeading().length();
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("@")) {
                continue;
            }
            if (line.startsWith("Feature:")) {
                featureName = line.substring(line.indexOf(':') + 1).trim();
                inFeatureDescription = true;
                continue;
            }
            if (inFeatureDescription) {
                if (line.startsWith("Before every scenario:")
                        || line.startsWith("Background:")
                        || line.startsWith("Scenario:")
                        || STEP.matcher(line).matches()) {
                    inFeatureDescription = false;
                } else {
                    featureDescription.add(line);
                    continue;
                }
            }
            if (line.startsWith("Before every scenario:")
                    || line.startsWith("Background:")) {
                if (currentScenario != null) {
                    throw new TestFailureException(
                            "background must be declared before scenarios in " + file);
                }
                inBackground = true;
                currentSteps = backgroundSteps;
                currentStepIndent = -1;
                continue;
            }
            if (line.startsWith("Scenario:")) {
                if (currentScenario != null) {
                    scenarios.add(new Scenario(currentScenario, List.copyOf(currentSteps),
                            List.copyOf(currentOnFailSteps)));
                }
                currentScenario = line.substring(line.indexOf(':') + 1).trim();
                currentSteps = new ArrayList<>(backgroundSteps);
                currentOnFailSteps = new ArrayList<>();
                currentStepIndent = -1;
                currentOnFailStepIndent = -1;
                inBackground = false;
                inOnFail = false;
                continue;
            }
            if (line.equalsIgnoreCase("On fail:")) {
                if (currentScenario == null) {
                    throw new TestFailureException("On fail must be inside a scenario in " + file + ": " + line);
                }
                if (inOnFail) {
                    throw new TestFailureException("duplicate On fail block in " + file + ": " + line);
                }
                inOnFail = true;
                currentOnFailStepIndent = -1;
                continue;
            }
            if (inOnFail) {
                if (!currentOnFailSteps.isEmpty()
                        && currentOnFailStepIndent >= 0
                        && indent > currentOnFailStepIndent) {
                    Step previous = currentOnFailSteps.get(currentOnFailSteps.size() - 1);
                    previous.setText(previous.getText() + " " + line);
                    continue;
                }
                Matcher verify = VERIFY.matcher(line);
                if (verify.matches()) {
                    currentOnFailSteps.add(new Step("Verify", verify.group(1).trim(), sourceLine));
                    currentOnFailStepIndent = indent;
                    continue;
                }
                throw new TestFailureException("On fail accepts Verify steps only in " + file + ": " + line);
            }
            if (!currentSteps.isEmpty() && currentStepIndent >= 0 && indent > currentStepIndent) {
                Step previous = currentSteps.get(currentSteps.size() - 1);
                previous.setText(previous.getText() + " " + line);
                continue;
            }
            if (VERIFY.matcher(line).matches()) {
                throw new TestFailureException("Verify is only allowed inside On fail in " + file + ": " + line);
            }
            Matcher matcher = STEP.matcher(line);
            if (matcher.matches()) {
                if (currentScenario == null && !inBackground) {
                    throw new TestFailureException("step outside a scenario in " + file + ": " + line);
                }
                currentSteps.add(new Step(matcher.group(1), matcher.group(2).trim(), sourceLine));
                currentStepIndent = indent;
            }
        }
        if (currentScenario != null) {
            scenarios.add(new Scenario(currentScenario, List.copyOf(currentSteps),
                    List.copyOf(currentOnFailSteps)));
        }
        if (scenarios.isEmpty()) {
            throw new TestFailureException("feature has no scenarios: " + file);
        }
        return new Feature(null, featureName, String.join(" ", featureDescription).trim(), List.copyOf(scenarios),
                List.copyOf(imports), runtime, Map.copyOf(aliases));
    }
    private static String unquote(String value) {
        if (value.length() >= 2
                && ((value.startsWith("'") && value.endsWith("'"))
                || (value.startsWith("\"") && value.endsWith("\"")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

}
