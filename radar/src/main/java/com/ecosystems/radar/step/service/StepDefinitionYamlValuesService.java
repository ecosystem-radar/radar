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

package com.ecosystems.radar.step.service;

import lombok.NonNull;
import com.ecosystems.radar.step.model.StepParameterDefinition;
import org.springframework.lang.Nullable;
import java.util.Collection;
import org.springframework.lang.Nullable;
import java.util.List;
import org.springframework.lang.Nullable;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class StepDefinitionYamlValuesService {

    public String text(@NonNull Map<String, Object> data, @NonNull String field) {
        Object value = data.get(field);
        return String.valueOf(value);
    }

    public List<String> texts(@Nullable Object value) {
        if (value == null) {
            return List.of();
        }
        if (value instanceof String text) {
            return List.of(text);
        }
        if (value instanceof Collection<?> values) {
            return values.stream().map(String::valueOf).toList();
        }
        throw new IllegalStateException("expected a string or list, got " + value.getClass().getSimpleName());
    }

    public List<StepParameterDefinition> parameters(@Nullable Object value) {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof Collection<?> values)) {
            throw new IllegalStateException("parameters must be a list");
        }
        return values.stream().map(item -> {
            if (!(item instanceof Map<?, ?> map)) {
                throw new IllegalStateException("each parameter must be a map");
            }
            String name = String.valueOf(map.get("name"));
            String type = map.get("type") == null ? "String" : String.valueOf(map.get("type")).trim();
            if (!Set.of("String", "File", "Directory").contains(type)) {
                throw new IllegalStateException("unsupported type '" + type + "' for step parameter '" + name + "'");
            }
            return new StepParameterDefinition(
                    name,
                    String.valueOf(map.get("description")),
                    Boolean.TRUE.equals(map.get("required")),
                    type);
        }).toList();
    }
}
