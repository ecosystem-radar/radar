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

package com.ecosystem.radar.tests.plan.mapper;

import com.ecosystem.radar.tests.feature.mapper.FeatureMapper;
import com.ecosystem.radar.tests.plan.dto.PlanItemDto;
import com.ecosystem.radar.tests.plan.dto.PlanItemExecutionResultDto;
import com.ecosystem.radar.tests.plan.dto.PlanExecutionResultDto;
import com.ecosystem.radar.tests.plan.dto.PlanRunStateDto;
import com.ecosystems.radar.plan.model.PlanItem;
import com.ecosystems.radar.plan.model.PlanItemExecutionResult;
import com.ecosystems.radar.plan.model.PlanExecutionResult;
import com.ecosystems.radar.plan.model.PlanRunState;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring", uses = FeatureMapper.class)
public interface PlanMapper {

    PlanExecutionResultDto toDto(PlanExecutionResult result);

    PlanItemExecutionResultDto toDto(PlanItemExecutionResult result);

    PlanItemDto toDto(PlanItem item);

    PlanRunStateDto toDto(PlanRunState state);
}
