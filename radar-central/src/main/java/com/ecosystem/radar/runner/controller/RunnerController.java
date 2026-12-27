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

package com.ecosystem.radar.runner.controller;

import com.ecosystem.radar.runner.dto.RunnerDto;
import com.ecosystem.radar.runner.model.AttachRunnerRequest;
import com.ecosystem.radar.runner.model.CreateRunnerRequest;
import com.ecosystem.radar.runner.model.UpdateRunnerDefaultRequest;
import com.ecosystem.radar.runner.service.RunnerService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RunnerController {

    private final RunnerService service;

    @GetMapping("/runners")
    public List<RunnerDto> list() {
        return service.list();
    }

    @PostMapping("/runners")
    @ResponseStatus(HttpStatus.CREATED)
    public RunnerDto create(@Valid @NonNull @RequestBody CreateRunnerRequest request) {
        return service.create(request.getName(), request.getType());
    }

    @PostMapping("/runners/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RunnerDto register(@Valid @NonNull @RequestBody CreateRunnerRequest request) {
        return service.register(request.getName(), request.getType());
    }

    @PostMapping("/runners/attach")
    public RunnerDto attach(@Valid @NonNull @RequestBody AttachRunnerRequest request) {
        return service.attach(request.getId(), request.getType());
    }

    @PostMapping("/runners/{runnerId}/heartbeat")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void heartbeat(@NonNull @PathVariable String runnerId) {
        service.heartbeat(runnerId);
    }

    @PatchMapping("/runners/{runnerId}/default")
    public RunnerDto updateDefault(@NonNull @PathVariable String runnerId,
                                   @Valid @NonNull @RequestBody UpdateRunnerDefaultRequest request) {
        return service.updateDefault(runnerId, request.isDefaultRunner());
    }

    @DeleteMapping("/runners/{runnerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@NonNull @PathVariable String runnerId) {
        service.delete(runnerId);
    }
}
