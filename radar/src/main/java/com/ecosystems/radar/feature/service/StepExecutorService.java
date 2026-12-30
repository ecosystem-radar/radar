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
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.step.model.MatchedStep;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.registry.ScanStepRegistry;
import com.ecosystems.radar.step.service.StepParameterValidator;
import com.ecosystems.radar.step.model.Step;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Dispatches scenario steps using the patterns declared in each step definition.yaml.
 * No step text patterns live in Java.
 */
@Component
public class StepExecutorService {

    private final ScanStepRegistry registry;
    private final StepParameterValidator parameterValidator;

    public StepExecutorService(@NonNull ScanStepRegistry registry, @NonNull StepParameterValidator parameterValidator) {
        this.registry = registry;
        this.parameterValidator = parameterValidator;
    }

    public StepExecutionResultData execute(@NonNull Step step, @NonNull ScanContext context, @NonNull Set<String> imports) {
        MatchedStep matched = registry.match(step.getText(), imports)
                .orElseThrow(() -> {
                    StepDefinition definition = registry.definitionFor(step.getText()).orElse(null);
                    if (definition == null) {
                        return new TestFailureException(
                                "undefined step: " + step.getKeyword() + " " + step.getText());
                    }
                    return new TestFailureException("step not imported: " + step.getKeyword() + " " + step.getText()
                            + " (add import " + definition.getPackageName() + "@" + definition.getVersion() + ")");
                });
        parameterValidator.validate(matched.getDefinition().getStepDefinition(), matched.getParameters());
        context.setParameters(matched.getParameters());
        return matched.getStep().execute(context);
    }
}
