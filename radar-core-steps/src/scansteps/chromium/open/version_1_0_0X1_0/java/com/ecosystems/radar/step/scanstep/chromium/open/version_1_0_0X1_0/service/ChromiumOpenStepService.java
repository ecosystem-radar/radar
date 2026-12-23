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

package com.ecosystems.radar.step.scanstep.chromium.open.version_1_0_0X1_0.service;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.library.chromium.ChromiumClientService;
import com.ecosystems.radar.library.chromium.ChromiumPage;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.model.ScanStep;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.scanstep.chromium.open.version_1_0_0X1_0.model.ChromiumOpenStepDefinition;
import com.ecosystems.radar.step.scanstep.chromium.open.version_1_0_0X1_0.repository.ChromiumOpenStepDefinitionRepository;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ChromiumOpenStepService implements ScanStep {

    private final ChromiumOpenStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;
    private final ChromiumClientService chromium;

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        ChromiumPage page = chromium.open(
                context.parameters().get("browser"),
                context.parameters().get("url"));
        context.setBody(page.getHtml());
        context.headers().put("chromiumUrl", page.getUrl());
        context.headers().put("chromiumTitle", page.getTitle());
        context.headers().put("chromiumHtml", page.getHtml());
        return StepExecutionResultData.success();
    }

    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new ChromiumOpenStepDefinition(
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
