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

package com.ecosystems.radar.scansteps.scanstep.http.delete.version_1_0_0.service;

import com.ecosystems.radar.facility.http.HttpAssertionsService;
import com.ecosystems.radar.facility.http.HttpClientService;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.ecosystems.radar.scansteps.model.ScanStep;
import com.ecosystems.radar.scansteps.model.StepDefinition;
import com.ecosystems.radar.scansteps.repository.TestStepResourcesRepository;
import com.ecosystems.radar.scansteps.service.StepDefinitionYamlValuesService;
import com.ecosystems.radar.scansteps.scanstep.http.delete.version_1_0_0.model.HttpDeleteStepDefinition;
import com.ecosystems.radar.scansteps.scanstep.http.delete.version_1_0_0.repository.HttpDeleteStepDefinitionRepository;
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
    public void execute(ScanContext context) {
        String url = context.parameters().get("url");
        String parameters = context.parameters().get("parameters");
        Map<String, Object> values = resources.variables(parameters);
        Map<String, String> query = new LinkedHashMap<>();
        values.forEach((key, value) -> query.put(key, String.valueOf(value)));
        client.execute(context, "DELETE", url, query, null);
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
