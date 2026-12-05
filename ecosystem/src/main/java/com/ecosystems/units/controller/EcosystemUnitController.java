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

package com.ecosystems.units.controller;

import com.ecosystems.units.dto.EcosystemUnitDefinitionDto;
import com.ecosystems.units.dto.EcosystemUnitSourceDto;
import com.ecosystems.units.repository.EcosystemUnitDescriptionRepository;
import com.ecosystems.units.service.EcosystemUnitService;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/units")
@RequiredArgsConstructor
public class EcosystemUnitController {

    private final List<EcosystemUnitService> unitServices;
    private final EcosystemUnitDescriptionRepository descriptions;

    @GetMapping
    public List<EcosystemUnitDefinitionDto> list() {
        return unitServices.stream()
                .sorted(Comparator.comparing(EcosystemUnitService::getType)
                        .thenComparing(EcosystemUnitService::getVersion))
                .map(service -> {
                    var definition = service.getDefinition();
                    Object example = descriptions.load(definition.getDirectory()).get("example");
                    return new EcosystemUnitDefinitionDto(
                            service.getType() + "-" + service.getVersion(),
                            definition.getType(),
                            service.getVersion(),
                            definition.getDescription(),
                            definition.isHealthchecked(),
                            example == null ? null : String.valueOf(example));
                })
                .toList();
    }

    @GetMapping("/{unit}/source")
    public EcosystemUnitSourceDto source(@PathVariable String unit) {
        EcosystemUnitService service = unitServices.stream()
                .filter(candidate -> (candidate.getType() + "-" + candidate.getVersion()).equals(unit))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ecosystem unit not found"));
        return new EcosystemUnitSourceDto(unit, descriptions.source(service.getDefinition().getDirectory()));
    }
}
