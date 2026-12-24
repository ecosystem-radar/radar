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

package com.ecosystems.radar.step.scanstep.http.post.version_1_0_0X1_0.service;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.library.http.HttpAssertionsService;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.library.http.HttpClientService;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.model.ScanStep;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import com.ecosystems.radar.step.scanstep.http.post.version_1_0_0X1_0.model.HttpPostStepDefinition;
import com.ecosystems.radar.step.scanstep.http.post.version_1_0_0X1_0.repository.HttpPostStepDefinitionRepository;
import java.util.Map;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class HttpPostStepService implements ScanStep {

    private final HttpPostStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;
    private final TestStepResourcesRepository resources;
    private final HttpClientService client;
    private final ObjectMapper mapper;

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String url = context.parameters().get("url");
        String bodyPath = context.parameters().get("body");
        JsonNode body;
        try {
            body = mapper.readTree(resources.readFile(bodyPath));
        } catch (JsonProcessingException e) {
            throw new TestFailureException("invalid JSON body " + bodyPath + ": " + e.getMessage(), e);
        }
        client.execute(context, "POST", url, Map.of(), body);
        return StepExecutionResultData.success();
    }

    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new HttpPostStepDefinition(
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
