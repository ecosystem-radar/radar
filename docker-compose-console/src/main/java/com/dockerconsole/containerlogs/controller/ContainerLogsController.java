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

package com.dockerconsole.containerlogs.controller;

import com.dockerconsole.containerlogs.dto.ContainerLogsDto;
import com.dockerconsole.containerlogs.mapper.ContainerLogsMapper;
import com.dockerconsole.containerlogs.service.ContainerLogsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/grounds")
@RequiredArgsConstructor
public class ContainerLogsController {

    private final ContainerLogsService logsService;
    private final ContainerLogsMapper logsMapper;

    @GetMapping("/{ground}/containers/{container}/logs")
    public ContainerLogsDto logs(@PathVariable String ground,
                                 @PathVariable String container,
                                 @RequestParam(defaultValue = "250") int tail) {
        return logsMapper.fromModelToDto(logsService.logs(ground, container, tail));
    }
}
