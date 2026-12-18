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

package com.ecosystem.radar.user.controller;

import lombok.NonNull;

import com.ecosystem.radar.user.dto.UserDto;
import com.ecosystem.radar.user.model.CreateRequest;
import com.ecosystem.radar.user.model.UpdateRequest;
import com.ecosystem.radar.user.model.User;
import com.ecosystem.radar.user.mapper.UserMapper;
import com.ecosystem.radar.user.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService service;
    private final UserMapper mapper;

    @GetMapping
    public List<UserDto> findAll() {
        return service.findAll().stream().map(mapper::fromModelToDto).toList();
    }

    @GetMapping("/{id}")
    public UserDto findById(@NonNull @PathVariable String id) {
        return mapper.fromModelToDto(service.findById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserDto create(@Valid @NonNull @RequestBody CreateRequest request) {
        return mapper.fromModelToDto(service.create(request));
    }

    @PutMapping("/{id}")
    public UserDto update(@NonNull @PathVariable String id, @Valid @NonNull @RequestBody UpdateRequest request) {
        return mapper.fromModelToDto(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@NonNull @PathVariable String id) {
        service.delete(id);
    }

}
