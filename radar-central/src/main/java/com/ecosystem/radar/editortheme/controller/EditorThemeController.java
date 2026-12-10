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

package com.ecosystem.radar.editortheme.controller;

import com.ecosystem.radar.editortheme.dto.ActivateEditorThemeRequest;
import com.ecosystem.radar.editortheme.dto.EditorLanguageDto;
import com.ecosystem.radar.editortheme.dto.EditorThemeDto;
import com.ecosystem.radar.editortheme.dto.SaveEditorThemeRequest;
import com.ecosystem.radar.editortheme.service.EditorThemeService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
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
@RequestMapping("/api")
@RequiredArgsConstructor
public class EditorThemeController {
    private final EditorThemeService service;

    @GetMapping("/editor-themes")
    public List<EditorThemeDto> list() { return service.list(); }

    @GetMapping("/editor-themes/active")
    public EditorThemeDto active() { return service.active(); }

    @PutMapping("/editor-themes/active")
    public EditorThemeDto activate(@RequestBody ActivateEditorThemeRequest request) {
        if (request.themeId() == null || request.themeId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "themeId is required");
        }
        try {
            return service.activate(UUID.fromString(request.themeId()));
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "themeId must be a UUID");
        }
    }

    @GetMapping("/editor-themes/{id}")
    public EditorThemeDto get(@PathVariable UUID id) { return service.get(id); }

    @PostMapping("/editor-themes")
    @ResponseStatus(HttpStatus.CREATED)
    public EditorThemeDto create(@RequestBody SaveEditorThemeRequest request) { return service.create(request); }

    @PutMapping("/editor-themes/{id}")
    public EditorThemeDto update(@PathVariable UUID id, @RequestBody SaveEditorThemeRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/editor-themes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) { service.delete(id); }

    @GetMapping("/editor-languages")
    public List<EditorLanguageDto> languages() { return service.languages(); }
}
