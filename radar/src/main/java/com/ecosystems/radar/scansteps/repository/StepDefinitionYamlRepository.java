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

package com.ecosystems.radar.scansteps.repository;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import org.springframework.stereotype.Repository;
import org.yaml.snakeyaml.Yaml;

/** Loads per-step definition.yaml resources from the classpath. */
@Repository
@SuppressWarnings("unchecked")
public class StepDefinitionYamlRepository {

    private final Yaml yaml = new Yaml();

    public Map<String, Object> load(String step) {
        return loadResourceFile("scansteps/" + step + "/definition.yaml");
    }

    public Map<String, Object> loadFacility(String step) {
        return loadResourceFile("scansteps/" + step + "/facility.yaml");
    }

    public Map<String, Object> loadResource(String path) {
        return loadResourceFile(path);
    }

    private Map<String, Object> loadResourceFile(String path) {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        InputStream input = loader == null ? null : loader.getResourceAsStream(path);
        if (input == null) {
            input = StepDefinitionYamlRepository.class.getClassLoader().getResourceAsStream(path);
        }
        if (input == null) {
            return Map.of();
        }
        try (InputStream stream = input) {
            Object value = yaml.load(stream);
            if (!(value instanceof Map<?, ?>)) {
                throw new IllegalStateException(path + " must contain a mapping");
            }
            return (Map<String, Object>) value;
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + path + ": " + e.getMessage(), e);
        }
    }
}
