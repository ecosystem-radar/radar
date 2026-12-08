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

package com.ecosystems.radar.scansteps.scanstep.mongodb.model;

import com.ecosystems.radar.scansteps.model.ScanStep;
import com.ecosystems.radar.scansteps.model.StepDefinition;
import com.ecosystems.radar.scansteps.repository.StepDefinitionYamlRepository;
import com.ecosystems.radar.scansteps.service.StepDefinitionYamlValuesService;
import java.util.Map;

public abstract class AbstractMongoStep implements ScanStep {

    private final StepDefinitionYamlRepository repository;
    private final StepDefinitionYamlValuesService values;
    private final String path;

    protected AbstractMongoStep(StepDefinitionYamlRepository repository,
                                StepDefinitionYamlValuesService values, String path) {
        this.repository = repository;
        this.values = values;
        this.path = path;
    }

    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = repository.load(path);
        return new MongoStepDefinition(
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
