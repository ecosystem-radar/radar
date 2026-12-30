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

package com.ecosystems.radar.step.registry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.ecosystems.radar.step.model.*;
import org.springframework.stereotype.Component;

/**
 * Compiles step definition templates from each step's definition.yaml into
 * regexes and dispatches matched steps to their ScanStep implementation.
 */
@Component
public class ScanStepRegistry {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Set<String> PARAMETER_TYPES = Set.of("String", "File", "Directory");

    private final List<StepDefinition> stepDefinitions;
    private final List<CompiledStepDefinition> definitions;
    private final Map<String, ScanStep> stepsByName;

    public ScanStepRegistry(List<ScanStep> steps) {
        this.stepsByName = steps.stream()
                .collect(Collectors.toMap(step -> step.getStepDefinition().getName(), step -> step));
        this.stepDefinitions = steps.stream()
                .map(ScanStep::getStepDefinition)
                .toList();

        List<CompiledStepDefinition> compiled = new ArrayList<>();
        for (StepDefinition definition : stepDefinitions) {
            Map<String, String> parameterTypes = definition.getParameters().stream()
                    .collect(Collectors.toMap(StepParameterDefinition::getName, StepParameterDefinition::getType,
                            (left, right) -> right));
            List<StepPattern> patterns = definition.getStepDefinition().stream()
                    .map(template -> compile(template, parameterTypes))
                    .toList();
            compiled.add(new CompiledStepDefinition(definition, List.copyOf(patterns)));
        }
        this.definitions = List.copyOf(compiled);
    }

    public List<StepDefinition> stepDefinitions() {
        return stepDefinitions;
    }

    public List<CompiledStepDefinition> definitions() {
        return definitions;
    }

    public Optional<MatchedStep> match(String text) {
        return match(text, null);
    }

    public Optional<MatchedStep> match(String text, Set<String> imports) {
        for (CompiledStepDefinition definition : definitions) {
            if (imports != null && !imports.contains(key(definition.getStepDefinition()))) {
                continue;
            }
            for (StepPattern stepPattern : definition.getPatterns()) {
                Matcher matcher = stepPattern.getPattern().matcher(text);
                if (!matcher.matches()) {
                    continue;
                }
                Map<String, String> parameters = new LinkedHashMap<>();
                for (int i = 0; i < stepPattern.getParameterNames().size(); i++) {
                    parameters.put(stepPattern.getParameterNames().get(i), matcher.group(i + 1));
                }
                ScanStep step = stepsByName.get(definition.getStepDefinition().getName());
                return Optional.of(new MatchedStep(definition, step, parameters));
            }
        }
        return Optional.empty();
    }

    public boolean hasStep(String packageName, String version) {
        String key = packageName + "@" + version;
        return definitions.stream().anyMatch(definition -> key(definition.getStepDefinition()).equals(key));
    }

    public Optional<StepDefinition> definitionFor(String text) {
        for (CompiledStepDefinition definition : definitions) {
            for (StepPattern stepPattern : definition.getPatterns()) {
                if (stepPattern.getPattern().matcher(text).matches()) {
                    return Optional.of(definition.getStepDefinition());
                }
            }
        }
        return Optional.empty();
    }

    private static String key(StepDefinition definition) {
        return definition.getPackageName() + "@" + definition.getVersion();
    }

    private static StepPattern compile(String template, Map<String, String> parameterTypes) {
        StringBuilder regex = new StringBuilder("^");
        List<String> names = new ArrayList<>();
        int cursor = 0;
        while (true) {
            int open = template.indexOf('{', cursor);
            if (open < 0) {
                regex.append(Pattern.quote(template.substring(cursor)));
                break;
            }
            int close = template.indexOf('}', open);
            if (close < 0) {
                throw new IllegalStateException("unclosed placeholder in step definition: " + template);
            }
            regex.append(Pattern.quote(template.substring(cursor, open)));
            String declaration = template.substring(open + 1, close).trim();
            int colon = declaration.indexOf(':');
            String name = colon < 0 ? declaration : declaration.substring(0, colon).trim();
            if (colon >= 0) {
                String type = declaration.substring(colon + 1).trim();
                if (type.isEmpty()) {
                    throw new IllegalStateException("missing parameter type in step definition: " + template);
                }
                if (!PARAMETER_TYPES.contains(type)) {
                    throw new IllegalStateException("unsupported parameter type '" + type
                            + "' in step definition: " + template);
                }
                String declaredType = parameterTypes.get(name);
                if (declaredType != null && !declaredType.equals(type)) {
                    throw new IllegalStateException("placeholder type '" + type + "' for parameter '" + name
                            + "' does not match declared type '" + declaredType + "' in step definition: " + template);
                }
            }
            if (name.isEmpty()) {
                throw new IllegalStateException("empty placeholder in step definition: " + template);
            }
            char previous = open > 0 ? template.charAt(open - 1) : 0;
            char next = close + 1 < template.length() ? template.charAt(close + 1) : 0;
            if (previous == '\'' && next == '\'') {
                regex.append("([^']+)");
            } else if (previous == '"' && next == '"') {
                regex.append("([^\"]+)");
            } else {
                regex.append("(.+?)");
            }
            names.add(name);
            cursor = close + 1;
        }
        regex.append("$");
        return new StepPattern(Pattern.compile(regex.toString(), FLAGS), List.copyOf(names));
    }
}
