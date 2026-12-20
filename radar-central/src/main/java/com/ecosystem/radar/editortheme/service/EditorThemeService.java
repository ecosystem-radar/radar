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

package com.ecosystem.radar.editortheme.service;

import lombok.NonNull;

import com.ecosystem.radar.editortheme.dto.EditorLanguageDto;
import com.ecosystem.radar.editortheme.dto.EditorThemeDto;
import com.ecosystem.radar.editortheme.dto.SaveEditorThemeRequest;
import com.ecosystem.radar.editortheme.entity.EditorLanguageEntity;
import com.ecosystem.radar.editortheme.entity.EditorThemeEntity;
import com.ecosystem.radar.editortheme.entity.EditorThemeSettingEntity;
import com.ecosystem.radar.editortheme.repository.EditorLanguageRepository;
import com.ecosystem.radar.editortheme.repository.EditorThemeRepository;
import com.ecosystem.radar.editortheme.repository.EditorThemeSettingRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class EditorThemeService {
    private static final String DARK_SLUG = "radar-dark";
    private final EditorThemeRepository themes;
    private final EditorThemeSettingRepository settings;
    private final EditorLanguageRepository languages;
    private final EditorThemeValidator validator;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<EditorThemeDto> list() {
        return themes.findAllByOrderByBuiltinDescNameAsc().stream().map(this::dto).toList();
    }

    @Transactional(readOnly = true)
    public EditorThemeDto get(@NonNull String id) {
        return dto(find(id));
    }

    @Transactional
    public EditorThemeDto create(@NonNull SaveEditorThemeRequest request) {
        String name = clean(request.getName());
        if (name.isBlank()) {
            throw bad("Theme name is required");
        }
        String appearance = appearance(request.getAppearance());
        validator.validate(request.getDefinition());
        Instant now = Instant.now();
        EditorThemeEntity entity = new EditorThemeEntity();
        entity.setId(UUID.randomUUID().toString());
        entity.setName(name);
        entity.setSlug(uniqueSlug(name));
        entity.setAppearance(appearance);
        entity.setSchemaVersion(1);
        entity.setDefinition(request.getDefinition());
        entity.setBuiltin(false);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return dto(themes.save(entity));
    }

    @Transactional
    public EditorThemeDto update(@NonNull String id, @NonNull SaveEditorThemeRequest request) {
        EditorThemeEntity entity = find(id);
        if (entity.isBuiltin()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Built-in themes cannot be edited");
        }
        String name = clean(request.getName());
        if (name.isBlank()) {
            throw bad("Theme name is required");
        }
        validator.validate(request.getDefinition());
        entity.setName(name);
        entity.setAppearance(appearance(request.getAppearance()));
        entity.setDefinition(request.getDefinition());
        entity.setUpdatedAt(Instant.now());
        return dto(themes.save(entity));
    }

    @Transactional
    public void delete(@NonNull String id) {
        EditorThemeEntity entity = find(id);
        if (entity.isBuiltin()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Built-in themes cannot be deleted");
        }
        if (activeTheme().getId().equals(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The active theme cannot be deleted");
        }
        themes.delete(entity);
    }

    @Transactional(readOnly = true)
    public EditorThemeDto active() {
        return dto(activeTheme());
    }

    @Transactional
    public EditorThemeDto activate(@NonNull String themeId) {
        EditorThemeEntity theme = find(themeId);
        EditorThemeSettingEntity setting = settings.findFirstByOrderByIdAsc().orElseGet(() -> {
            EditorThemeSettingEntity created = new EditorThemeSettingEntity();
            created.setId(UUID.randomUUID().toString());
            return created;
        });
        setting.setActiveThemeId(theme.getId());
        settings.save(setting);
        return dto(theme);
    }

    @Transactional(readOnly = true)
    public List<EditorLanguageDto> languages() {
        return languages.findAllByOrderByIdAsc().stream().map(this::languageDto).toList();
    }

    @Transactional
    public void ensureBuiltIns() {
        for (Builtin builtin : builtins()) {
            EditorThemeEntity entity = themes.findBySlug(builtin.slug()).orElseGet(EditorThemeEntity::new);
            boolean created = entity.getId() == null;
            Instant now = Instant.now();
            if (created) {
                entity.setId(UUID.randomUUID().toString());
                entity.setSlug(builtin.slug());
                entity.setCreatedAt(now);
            }
            entity.setName(builtin.name());
            entity.setAppearance(builtin.appearance());
            entity.setSchemaVersion(1);
            entity.setDefinition(builtin.definition());
            entity.setBuiltin(true);
            entity.setUpdatedAt(now);
            themes.save(entity);
        }
        if (settings.findFirstByOrderByIdAsc().isEmpty()) {
            EditorThemeEntity dark = themes.findBySlug(DARK_SLUG).orElseThrow();
            EditorThemeSettingEntity setting = new EditorThemeSettingEntity();
            setting.setId(UUID.randomUUID().toString());
            setting.setActiveThemeId(dark.getId());
            settings.save(setting);
        }
    }

    private EditorThemeEntity activeTheme() {
        String activeId = settings.findFirstByOrderByIdAsc()
                .map(EditorThemeSettingEntity::getActiveThemeId)
                .orElse(null);
        if (activeId != null) {
            return themes.findById(activeId).orElseGet(() -> themes.findBySlug(DARK_SLUG).orElseGet(this::firstTheme));
        }
        return themes.findBySlug(DARK_SLUG).orElseGet(this::firstTheme);
    }

    private EditorThemeEntity firstTheme() {
        return themes.findAllByOrderByBuiltinDescNameAsc().stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No editor themes configured"));
    }

    private EditorThemeEntity find(String id) {
        return themes.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Editor theme not found"));
    }

    private EditorThemeDto dto(EditorThemeEntity entity) {
        return new EditorThemeDto(entity.getId().toString(), entity.getName(), entity.getSlug(),
                entity.getAppearance(), entity.getSchemaVersion(), entity.getDefinition(), entity.isBuiltin(),
                entity.getCreatedAt(), entity.getUpdatedAt());
    }

    private EditorLanguageDto languageDto(EditorLanguageEntity entity) {
        List<String> extensions = entity.getExtensions() == null || entity.getExtensions().isBlank()
                ? List.of()
                : List.of(entity.getExtensions().split(",")).stream().map(String::trim).filter(item -> !item.isBlank()).toList();
        return new EditorLanguageDto(entity.getId(), entity.getName(), extensions, entity.getTokenizerKey());
    }

    private String appearance(String value) {
        String normalized = clean(value).toLowerCase(Locale.ROOT);
        return normalized.equals("light") ? "light" : "dark";
    }

    private String uniqueSlug(String name) {
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        if (base.isBlank()) {
            base = "theme";
        }
        String slug = base;
        int suffix = 2;
        while (themes.findBySlug(slug).isPresent()) {
            slug = base + "-" + suffix++;
        }
        return slug;
    }

    private String clean(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private List<Builtin> builtins() {
        return List.of(
                new Builtin("Radar Dark", DARK_SLUG, "dark", darkTheme()),
                new Builtin("Radar Light", "radar-light", "light", lightTheme()));
    }

    private JsonNode darkTheme() {
        return theme("dark", "#0d1521", "#d8e2f0", "#7dc8ff", "#2f6398", "#111f30", "#0a111b", "#4b6079", "#1d2c40");
    }

    private JsonNode lightTheme() {
        return theme("light", "#f7f9fc", "#1c2b3a", "#1769aa", "#7fb0e0", "#edf3fa", "#eef3f8", "#6b7d91", "#c8d5e3");
    }

    private JsonNode theme(String appearance, String background, String foreground, String caret,
                           String selection, String lineHighlight, String gutterBackground,
                           String gutterForeground, String border) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("schemaVersion", 1);
        ObjectNode base = root.putObject("base");
        base.put("background", background);
        base.put("foreground", foreground);
        base.put("caret", caret);
        base.put("selection", selection);
        base.put("lineHighlight", lineHighlight);
        base.put("gutterBackground", gutterBackground);
        base.put("gutterForeground", gutterForeground);
        base.put("border", border);
        ArrayNode rules = root.putArray("rules");
        if (appearance.equals("light")) {
            rule(rules, "#6b7d91", null, "italic", "comment");
            rule(rules, "#6f3fa0", null, "bold", "keyword", "keyword.control", "keyword.operator", "storage");
            rule(rules, "#1769aa", null, null, "keyword.control.step", "keyword.control.step.given", "keyword.control.step.when");
            rule(rules, "#1769aa", null, "bold", "keyword.control.feature", "keyword.control.scenario", "keyword.control.background", "keyword.control.aliases");
            rule(rules, "#6f3fa0", null, "bold", "keyword.control.import", "keyword.other.runtime");
            rule(rules, "#1769aa", null, null, "constant.numeric.yaml");
            rule(rules, "#b35c00", null, null, "entity.name.tag.yaml");
            rule(rules, "#0f7a5a", null, null, "constant.language.yaml");
            rule(rules, "#1769aa", null, null, "constant.numeric.version.import.rfl");
            rule(rules, "#0f6f91", null, null, "variable.other.alias");
            rule(rules, "#7a3e9d", null, null, "support.type.property-name.json");
            rule(rules, "#2f7a38", null, null, "string", "string.quoted", "string.quoted.double.json");
            rule(rules, "#1769aa", null, null, "constant.numeric.json", "constant.language.json", "constant.numeric.code");
            rule(rules, "#b35c00", null, null, "entity.name.tag.xml", "entity.name.tag.html");
            rule(rules, "#1769aa", null, null, "support.type.property-name.css");
            rule(rules, "#6f3fa0", null, "bold", "markup.heading.markdown");
            rule(rules, "#2f7a38", null, null, "markup.raw.markdown");
            rule(rules, "#6f3fa0", null, null, "entity.other.attribute-name");
            rule(rules, "#b45b12", null, null, "constant.numeric", "constant.numeric.version");
            rule(rules, "#1769aa", null, "bold", "entity.name.function", "support.function");
            rule(rules, "#6a3d9a", null, null, "entity.name.type", "support.type.property-name");
            rule(rules, "#1c2b3a", null, null, "variable", "variable.parameter", "variable.other.property");
            rule(rules, "#52677c", null, null, "punctuation");
            rule(rules, "#b42318", null, null, "invalid");
        } else {
            rule(rules, "#53637b", null, "italic", "comment");
            rule(rules, "#c792ea", null, "bold", "keyword", "keyword.control", "keyword.operator", "storage");
            rule(rules, "#82aaff", null, null, "keyword.control.step", "keyword.control.step.given", "keyword.control.step.when");
            rule(rules, "#c792ea", null, "bold", "keyword.control.feature", "keyword.control.scenario", "keyword.control.background", "keyword.control.aliases");
            rule(rules, "#c792ea", null, "bold", "keyword.control.import", "keyword.other.runtime");
            rule(rules, "#6897bb", null, null, "constant.numeric.yaml");
            rule(rules, "#e5a46a", null, null, "entity.name.tag.yaml");
            rule(rules, "#7fdbca", null, null, "constant.language.yaml");
            rule(rules, "#82aaff", null, null, "constant.numeric.version.import.rfl");
            rule(rules, "#82aaff", null, null, "variable.other.alias");
            rule(rules, "#9876aa", null, null, "support.type.property-name.json");
            rule(rules, "#6a8759", null, null, "string", "string.quoted", "string.quoted.double.json");
            rule(rules, "#6897bb", null, null, "constant.numeric.json", "constant.language.json", "constant.numeric.code");
            rule(rules, "#e5a46a", null, null, "entity.name.tag.xml", "entity.name.tag.html");
            rule(rules, "#6897bb", null, null, "support.type.property-name.css");
            rule(rules, "#c792ea", null, "bold", "markup.heading.markdown");
            rule(rules, "#7fdbca", null, null, "markup.raw.markdown");
            rule(rules, "#c792ea", null, null, "entity.other.attribute-name");
            rule(rules, "#f78c6c", null, null, "constant.numeric", "constant.numeric.version");
            rule(rules, "#82aaff", null, null, "entity.name.function", "support.function");
            rule(rules, "#ffcb6b", null, null, "entity.name.type", "support.type.property-name");
            rule(rules, "#d8e2f0", null, null, "variable", "variable.parameter", "variable.other.property");
            rule(rules, "#7e93ad", null, null, "punctuation");
            rule(rules, "#ff6b81", null, null, "invalid");
        }
        return root;
    }

    private void rule(ArrayNode rules, String foreground, String background, String fontStyle, String... scopes) {
        ObjectNode rule = rules.addObject();
        ArrayNode scope = rule.putArray("scope");
        for (String value : scopes) {
            scope.add(value);
        }
        rule.put("foreground", foreground);
        if (background != null) {
            rule.put("background", background);
        }
        if (fontStyle != null) {
            rule.put("fontStyle", fontStyle);
        }
    }

    private record Builtin(String name, String slug, String appearance, JsonNode definition) {
    }
}
