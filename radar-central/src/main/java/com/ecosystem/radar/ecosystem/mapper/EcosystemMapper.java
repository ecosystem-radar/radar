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

package com.ecosystem.radar.ecosystem.mapper;

import com.ecosystem.radar.ecosystem.dto.EcosystemDefinitionDto;
import com.ecosystem.radar.ecosystem.dto.EcosystemSummaryDto;
import com.ecosystem.radar.ecosystem.dto.ResourceEntryDto;
import com.ecosystem.radar.ecosystem.dto.ResourceFileDto;
import com.ecosystem.radar.ecosystem.dto.UnitDto;
import com.ecosystems.ecosystem.model.Ecosystem;
import com.ecosystems.ecosystem.model.ResourceEntry;
import com.ecosystems.ecosystem.model.ResourceFile;
import com.ecosystems.units.model.EcosystemUnit;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface EcosystemMapper {

    @Mapping(target = "name", expression = "java(unit.getName())")
    @Mapping(target = "type", expression = "java(unit.getUnitDefinition().getType())")
    @Mapping(target = "healthchecked", expression = "java(unit.getUnitDefinition().isHealthchecked())")
    @Mapping(target = "description", expression = "java(unit.getUnitDefinition().getDescription())")
    @Mapping(target = "tags", expression = "java(unit.getTags())")
    UnitDto fromModelToDto(EcosystemUnit unit);

    @Mapping(target = "tags", expression = "java(tagCounts(ecosystem))")
    EcosystemSummaryDto fromModelToSummaryDto(Ecosystem ecosystem);

    @Mapping(target = "units", source = "units")
    EcosystemDefinitionDto fromModelToDefinitionDto(Ecosystem ecosystem);

    ResourceEntryDto fromModelToDto(ResourceEntry entry);

    ResourceFileDto fromModelToDto(ResourceFile file);

    default Map<String, Long> tagCounts(Ecosystem ecosystem) {
        return ecosystem.getUnits().stream()
                .flatMap(unit -> unit.getTags().stream())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    }
}
