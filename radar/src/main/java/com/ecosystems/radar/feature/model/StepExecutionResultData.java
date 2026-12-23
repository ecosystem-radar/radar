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

package com.ecosystems.radar.feature.model;

import com.ecosystems.radar.step.model.Attachment;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/** Outcome of one scan step, including human-readable errors and evidence. */
@NoArgsConstructor
@Data
@AllArgsConstructor
public class StepExecutionResultData {
    private boolean success;
    @NonNull
    private List<String> errorMessage = new ArrayList<>();
    @NonNull
    private List<Attachment> attachments = new ArrayList<>();

    public static StepExecutionResultData success() {
        return new StepExecutionResultData(true, List.of(), List.of());
    }

    public static StepExecutionResultData failure(String errorMessage, List<Attachment> attachments) {
        return new StepExecutionResultData(false, List.of(errorMessage), List.copyOf(attachments));
    }

    public static StepExecutionResultData failure(List<String> errorMessage, List<Attachment> attachments) {
        return new StepExecutionResultData(false, List.copyOf(errorMessage), List.copyOf(attachments));
    }
}
