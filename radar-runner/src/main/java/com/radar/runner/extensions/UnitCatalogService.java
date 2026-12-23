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

package com.radar.runner.extensions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.radar.runner.home.RunnerPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Reads the runner's local unit extension catalog as typed entries. */
@Service
@RequiredArgsConstructor
public class UnitCatalogService {

    private final RunnerPaths paths;
    private final ObjectMapper json;

    public List<UnitCatalogEntry> units() {
        Path catalog = paths.getCacheDirectory().resolve("units").resolve("catalog.json");
        try {
            JsonNode document = json.readTree(Files.readString(catalog));
            List<UnitCatalogEntry> units = new ArrayList<>();
            for (JsonNode entry : document.path("units")) {
                units.add(new UnitCatalogEntry(
                        entry.path("type").asText(),
                        entry.path("version").asText(),
                        entry.path("file").asText(),
                        entry.path("service").asText()));
            }
            return units;
        } catch (IOException error) {
            throw new IllegalStateException("cannot read unit catalog " + catalog + ": " + error.getMessage(), error);
        }
    }
}
