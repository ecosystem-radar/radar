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

package com.ecosystem.radar.tests.feature.mapper;

import com.ecosystem.radar.tests.feature.dto.FeatureDto;
import com.ecosystem.radar.tests.feature.dto.FeatureExecutionResultDto;
import com.ecosystem.radar.tests.feature.dto.FeatureSummaryDto;
import com.ecosystem.radar.tests.feature.dto.FeatureSourceDto;
import com.ecosystem.radar.tests.feature.dto.ScenarioExecutionResultDto;
import com.ecosystem.radar.tests.feature.dto.ScenarioSummaryDto;
import com.ecosystem.radar.tests.feature.dto.StepExecutionResultDto;
import com.ecosystem.radar.tests.feature.dto.StepSummaryDto;
import com.ecosystems.radar.feature.model.FeatureExecutionResult;
import com.ecosystems.radar.feature.model.FeatureSource;
import com.ecosystems.radar.feature.model.FeatureSummary;
import com.ecosystems.radar.feature.model.ScenarioExecutionResult;
import com.ecosystems.radar.feature.model.ScenarioSummary;
import com.ecosystems.radar.feature.model.StepExecutionResult;
import com.ecosystems.radar.feature.model.StepSummary;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface FeatureSummaryMapper {

    FeatureSummaryDto toDto(FeatureSummary summary);

    ScenarioSummaryDto toDto(ScenarioSummary summary);

    StepSummaryDto toDto(StepSummary summary);

    FeatureExecutionResultDto toDto(FeatureExecutionResult result);

    ScenarioExecutionResultDto toDto(ScenarioExecutionResult result);

    StepExecutionResultDto toDto(StepExecutionResult result);

    FeatureSourceDto fromModelToDto(FeatureSource source);

    default FeatureDto toFeatureDto(String feature) {
        return new FeatureDto(feature);
    }
}
