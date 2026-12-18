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

package com.ecosystem.radar.tests.step.controller;

import lombok.NonNull;
import com.ecosystem.radar.tests.step.dto.StepSourceDto;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.registry.ScanStepRegistry;
import com.ecosystems.radar.step.service.StepSourceService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scansteps")
@RequiredArgsConstructor
public class ScanStepController {

    private final ScanStepRegistry registry;
    private final StepSourceService sourceService;

    @GetMapping("/steps")
    public List<StepDefinition> steps() {
        return registry.stepDefinitions();
    }

    @GetMapping("/steps/{name}/source")
    public StepSourceDto source(@NonNull @PathVariable String name) {
        String content = sourceService.source(name)
                .orElseThrow(() -> new IllegalArgumentException("step not found: " + name));
        return new StepSourceDto(name, content);
    }
}
