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

package com.ecosystems.radar.step.scanstep.vault.readsecretversion.version_1_21_4X1_0.service;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.library.vault.VaultClientService;
import com.ecosystems.radar.library.vault.VaultStepSupport;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.model.ScanStep;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.scanstep.vault.readsecretversion.version_1_21_4X1_0.model.VaultReadSecretVersionStepDefinition;
import com.ecosystems.radar.step.scanstep.vault.readsecretversion.version_1_21_4X1_0.repository.VaultReadSecretVersionStepDefinitionRepository;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class VaultReadSecretVersionStepService implements ScanStep {

    private final VaultReadSecretVersionStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;
    private final VaultStepSupport support;

    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new VaultReadSecretVersionStepDefinition(
                values.text(data, "name"),
                values.text(data, "type"),
                values.text(data, "group"),
                values.text(data, "description"),
                values.texts(data.get("stepDefinition")),
                values.parameters(data.get("parameters")),
                values.text(data, "package"),
                values.text(data, "version"));
    }

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String path = support.require(context, "path");
        String version = support.require(context, "version");
        String connection = support.require(context, "connection");
        return support.readVersion(context, path, version, connection);
    }
}
