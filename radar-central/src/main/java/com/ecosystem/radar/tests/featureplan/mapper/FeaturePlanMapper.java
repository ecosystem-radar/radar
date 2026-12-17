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

package com.ecosystem.radar.tests.featureplan.mapper;

import com.ecosystem.radar.tests.feature.mapper.FeatureSummaryMapper;
import com.ecosystem.radar.tests.featureplan.dto.FeaturePlanItemDto;
import com.ecosystem.radar.tests.featureplan.dto.FeaturePlanItemExecutionResultDto;
import com.ecosystem.radar.tests.featureplan.dto.FeaturePlanExecutionResultDto;
import com.ecosystem.radar.tests.featureplan.dto.FeaturePlanRunStateDto;
import com.ecosystem.radar.tests.featureplan.dto.FeaturePlanSummaryDto;
import com.ecosystems.radar.featureplan.model.FeaturePlanItem;
import com.ecosystems.radar.featureplan.model.FeaturePlanItemExecutionResult;
import com.ecosystems.radar.featureplan.model.FeaturePlanExecutionResult;
import com.ecosystems.radar.featureplan.model.FeaturePlanRunState;
import com.ecosystems.radar.featureplan.model.FeaturePlanSummary;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring", uses = FeatureSummaryMapper.class)
public interface FeaturePlanMapper {

    FeaturePlanExecutionResultDto toDto(FeaturePlanExecutionResult result);

    FeaturePlanItemExecutionResultDto toDto(FeaturePlanItemExecutionResult result);

    FeaturePlanSummaryDto toDto(FeaturePlanSummary summary);

    FeaturePlanItemDto toDto(FeaturePlanItem item);

    FeaturePlanRunStateDto toDto(FeaturePlanRunState state);
}
