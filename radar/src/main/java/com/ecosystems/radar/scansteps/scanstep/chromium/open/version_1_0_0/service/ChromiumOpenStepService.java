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

package com.ecosystems.radar.scansteps.scanstep.chromium.open.version_1_0_0.service;

import com.ecosystems.radar.facility.chromium.ChromiumClientService;
import com.ecosystems.radar.facility.chromium.ChromiumPage;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.ecosystems.radar.scansteps.model.ScanStep;
import com.ecosystems.radar.scansteps.model.StepDefinition;
import com.ecosystems.radar.scansteps.scanstep.chromium.open.version_1_0_0.model.ChromiumOpenStepDefinition;
import com.ecosystems.radar.scansteps.scanstep.chromium.open.version_1_0_0.repository.ChromiumOpenStepDefinitionRepository;
import com.ecosystems.radar.scansteps.service.StepDefinitionYamlValuesService;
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
    public void execute(ScanContext context) {
        ChromiumPage page = chromium.open(
                context.parameters().get("browser"),
                context.parameters().get("url"));
        context.setBody(page.getHtml());
        context.headers().put("chromiumUrl", page.getUrl());
        context.headers().put("chromiumTitle", page.getTitle());
        context.headers().put("chromiumHtml", page.getHtml());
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
