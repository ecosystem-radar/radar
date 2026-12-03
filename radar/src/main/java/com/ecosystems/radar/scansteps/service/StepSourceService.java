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

package com.ecosystems.radar.scansteps.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.Yaml;

/** Indexes raw definition.yaml resources by their declared step name. */
@Service
public class StepSourceService {

    private final Map<String, String> sources = new LinkedHashMap<>();
    private final Yaml yaml = new Yaml();

    public StepSourceService() {
        load();
    }

    public Optional<String> source(String name) {
        return Optional.ofNullable(sources.get(name));
    }

    private void load() {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:scansteps/**/definition.yaml");
            for (Resource resource : resources) {
                String content;
                try (InputStream input = resource.getInputStream()) {
                    content = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                }
                Object parsed = yaml.load(content);
                if (parsed instanceof Map<?, ?> map && map.get("name") != null) {
                    sources.put(String.valueOf(map.get("name")), content);
                }
            }
        } catch (IOException error) {
            throw new IllegalStateException("cannot index step definitions: " + error.getMessage(), error);
        }
    }
}
