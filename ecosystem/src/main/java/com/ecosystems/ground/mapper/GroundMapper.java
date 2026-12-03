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

package com.ecosystems.ground.mapper;

import com.ecosystems.ground.dto.CreateGroundDto;
import com.ecosystems.ground.dto.GroundSummaryDto;
import com.ecosystems.ground.model.Ground;
import java.nio.file.Files;
import java.nio.file.Path;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface GroundMapper {

    @Mapping(target = "groundDirectory", source = "directory")
    CreateGroundDto fromModelToDto(Ground ground);

    default String map(Path value) {
        return value == null ? null : value.toString();
    }

    default GroundSummaryDto toSummary(Path path) {
        return new GroundSummaryDto(
                path.getFileName().toString(),
                Files.isRegularFile(path.resolve("docker-compose.yml")));
    }
}
