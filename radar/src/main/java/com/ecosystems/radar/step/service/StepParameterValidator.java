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

package com.ecosystems.radar.step.service;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.model.StepParameterDefinition;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Validates step parameter values against the types declared in definition.yaml. */
@Component
@RequiredArgsConstructor
public class StepParameterValidator {

    private final TestStepResourcesRepository resources;

    public void validate(@NonNull StepDefinition definition, @NonNull Map<String, String> parameters) {
        Map<String, StepParameterDefinition> declarations = definition.getParameters().stream()
                .collect(Collectors.toMap(StepParameterDefinition::getName, Function.identity(), (left, right) -> right));
        for (Map.Entry<String, String> entry : parameters.entrySet()) {
            StepParameterDefinition declaration = declarations.get(entry.getKey());
            if (declaration == null || "String".equals(declaration.getType())) {
                continue;
            }
            String value = entry.getValue();
            try {
                if ("File".equals(declaration.getType())) {
                    resources.requireFile(value);
                } else if ("Directory".equals(declaration.getType())) {
                    resources.requireDirectory(value);
                } else {
                    throw new TestFailureException("unsupported parameter type: " + declaration.getType());
                }
            } catch (TestFailureException error) {
                throw new TestFailureException("step parameter '" + entry.getKey() + "' of type "
                        + declaration.getType() + " must be a valid "
                        + declaration.getType().toLowerCase() + " under /tests/resources: " + error.getMessage(), error);
            }
        }
    }
}
