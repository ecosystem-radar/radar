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

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class EditorThemeValidator {
    private static final Pattern COLOR = Pattern.compile("^#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$");
    private static final Set<String> FONT_STYLES = Set.of("normal", "italic", "bold", "underline");
    private static final Set<String> BASE_COLORS = Set.of(
            "background", "foreground", "caret", "selection", "lineHighlight",
            "gutterBackground", "gutterForeground", "border");

    public void validate(@NonNull JsonNode definition) {
        if (!definition.isObject()) {
            throw bad("definition must be an object");
        }
        if (definition.path("schemaVersion").asInt(0) != 1) {
            throw bad("unsupported editor theme schemaVersion");
        }
        JsonNode base = definition.path("base");
        if (!base.isObject()) {
            throw bad("definition.base must be an object");
        }
        for (String key : BASE_COLORS) {
            JsonNode value = base.get(key);
            if (value != null && !value.isNull()) {
                color(value, "base." + key);
            }
        }
        JsonNode rules = definition.path("rules");
        if (!rules.isArray()) {
            throw bad("definition.rules must be an array");
        }
        for (int index = 0; index < rules.size(); index++) {
            JsonNode rule = rules.get(index);
            if (!rule.isObject()) {
                throw bad("rule " + index + " must be an object");
            }
            JsonNode scope = rule.get("scope");
            if (scope == null || !(scope.isTextual() || scope.isArray()) || scope.isArray() && scope.isEmpty()) {
                throw bad("rule " + index + " needs a scope");
            }
            if (scope.isArray()) {
                for (JsonNode item : scope) {
                    if (!item.isTextual() || item.asText().isBlank()) {
                        throw bad("rule " + index + " has an invalid scope");
                    }
                }
            } else if (scope.asText().isBlank()) {
                throw bad("rule " + index + " has an invalid scope");
            }
            if (rule.has("foreground")) {
                color(rule.get("foreground"), "rule " + index + ".foreground");
            }
            if (rule.has("background")) {
                color(rule.get("background"), "rule " + index + ".background");
            }
            if (rule.has("fontStyle")) {
                String style = rule.get("fontStyle").asText("").toLowerCase(Locale.ROOT);
                if (!style.isBlank() && !FONT_STYLES.contains(style)) {
                    throw bad("rule " + index + " has an invalid fontStyle");
                }
            }
        }
    }

    private void color(JsonNode value, String field) {
        if (!value.isTextual() || !COLOR.matcher(value.asText()).matches()) {
            throw bad(field + " must be a hex color");
        }
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
