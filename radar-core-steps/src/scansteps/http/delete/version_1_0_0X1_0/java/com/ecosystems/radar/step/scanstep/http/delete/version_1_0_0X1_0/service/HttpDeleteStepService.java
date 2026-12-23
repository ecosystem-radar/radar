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

package com.ecosystems.radar.step.scanstep.http.delete.version_1_0_0X1_0.service;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.library.http.HttpAssertionsService;
import com.ecosystems.radar.library.http.HttpClientService;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.model.ScanStep;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import com.ecosystems.radar.step.scanstep.http.delete.version_1_0_0X1_0.model.HttpDeleteStepDefinition;
import com.ecosystems.radar.step.scanstep.http.delete.version_1_0_0X1_0.repository.HttpDeleteStepDefinitionRepository;
import java.util.Map;
import java.util.LinkedHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class HttpDeleteStepService implements ScanStep {

    private final HttpDeleteStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;
    private final TestStepResourcesRepository resources;
    private final HttpClientService client;

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String url = context.parameters().get("url");
        String parameters = context.parameters().get("parameters");
        Map<String, Object> values = resources.variables(parameters);
        Map<String, String> query = new LinkedHashMap<>();
        values.forEach((key, value) -> query.put(key, String.valueOf(value)));
        client.execute(context, "DELETE", url, query, null);
        return StepExecutionResultData.success();
    }

    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new HttpDeleteStepDefinition(
                values.text(data, "name"),
                values.text(data, "type"),
                values.text(data, "group"),
                values.text(data, "description"),
                values.texts(data.get("stepDefinition")),
                values.parameters(data.get("parameters")),
                values.text(data, "package"),
                values.text(data, "version"));
    }
}
