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

package com.ecosystems.units.repository;

import lombok.NonNull;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;
import org.yaml.snakeyaml.Yaml;

/** Loads one unit's description.yaml as a raw map. */
@Repository
public class EcosystemUnitDescriptionRepository {

    public String source(@NonNull String directory) {
        var resource = new ClassPathResource("ecosystems/units/" + directory + "/description.yaml");
        try (InputStream input = resource.getInputStream()) {
            return new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new IllegalStateException("cannot read " + directory + " description", error);
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> load(@NonNull String directory) {
        var resource = new ClassPathResource("ecosystems/units/" + directory + "/description.yaml");
        try (InputStream input = resource.getInputStream()) {
            Map<String, Object> data = new Yaml().load(input);
            return data == null ? Map.of() : data;
        } catch (IOException error) {
            throw new IllegalStateException("cannot read " + directory + " description", error);
        }
    }
}
