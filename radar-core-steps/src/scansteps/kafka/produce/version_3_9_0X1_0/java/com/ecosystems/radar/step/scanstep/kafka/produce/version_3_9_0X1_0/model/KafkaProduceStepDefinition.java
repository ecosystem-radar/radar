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

package com.ecosystems.radar.step.scanstep.kafka.produce.version_3_9_0X1_0.model;

import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.model.StepParameterDefinition;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Data;

/** Definition of the kafka-produce step, loaded from definition.yaml. */
@Data
@AllArgsConstructor
public class KafkaProduceStepDefinition implements StepDefinition {
    private String name;
    private String type;
    private String group;
    private String description;
    private List<String> stepDefinition;
    private List<StepParameterDefinition> parameters;
    private Map<String, Object> facilityProperties;
    private String packageName;
    private String version;
}
