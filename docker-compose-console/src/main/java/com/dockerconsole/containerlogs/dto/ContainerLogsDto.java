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

package com.dockerconsole.containerlogs.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;

/** Logs of one ground container. */
@Data
@AllArgsConstructor(access = AccessLevel.PUBLIC)
public class ContainerLogsDto {
    private String ecosystem;
    private String container;
    private String kind;
    private String containerName;
    private String state;
    private String health;
    private String status;
    private String elapsed;
    private String upIn;
    private int tail;
    private boolean truncated;
    private String logs;
    private String fetchedAt;
}
