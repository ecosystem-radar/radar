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

package com.ecosystem.radar.tests.resource.mapper;

import com.ecosystem.radar.tests.resource.dto.ResourceEntryDto;
import com.ecosystem.radar.tests.resource.dto.ResourceFileDto;
import com.ecosystems.radar.resource.model.ResourceEntry;
import com.ecosystems.radar.resource.model.ResourceFile;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ResourceMapper {

    ResourceEntryDto fromModelToDto(ResourceEntry entry);

    ResourceFileDto fromModelToDto(ResourceFile file);
}
