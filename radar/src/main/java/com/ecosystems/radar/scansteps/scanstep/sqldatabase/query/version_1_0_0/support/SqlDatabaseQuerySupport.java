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

package com.ecosystems.radar.scansteps.scanstep.sqldatabase.query.version_1_0_0.support;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.ecosystems.radar.scansteps.repository.TestStepResourcesRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SqlDatabaseQuerySupport {

    public static final String ROWS = "databaseQueryRows";

    private final TestStepResourcesRepository resources;
    private final ObjectMapper mapper;

    public List<Map<String, String>> contextRows(ScanContext context) {
        Object value = context.headers().get(ROWS);
        if (!(value instanceof List<?> list)) {
            throw new TestFailureException("no SQL query result recorded; run a SQL query step first");
        }
        List<Map<String, String>> rows = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new TestFailureException("invalid SQL query result row");
            }
            Map<String, String> row = new LinkedHashMap<>();
            map.forEach((key, field) -> row.put(String.valueOf(key),
                    field == null ? null : String.valueOf(field)));
            rows.add(row);
        }
        return rows;
    }

    public List<Map<String, String>> fileRows(String resource) {
        try {
            JsonNode root = mapper.readTree(resources.readFile(resource));
            List<JsonNode> nodes = new ArrayList<>();
            if (root.isArray()) {
                root.forEach(nodes::add);
            } else if (root.isObject()) {
                nodes.add(root);
            } else {
                throw new TestFailureException("expected row JSON must be an object or array: " + resource);
            }
            List<Map<String, String>> rows = new ArrayList<>();
            for (JsonNode node : nodes) {
                if (!node.isObject()) {
                    throw new TestFailureException("each expected row must be an object: " + resource);
                }
                Map<String, String> row = new LinkedHashMap<>();
                node.fields().forEachRemaining(entry -> row.put(entry.getKey(),
                        entry.getValue().isNull() ? null : entry.getValue().asText()));
                rows.add(row);
            }
            return rows;
        } catch (TestFailureException e) {
            throw e;
        } catch (Exception e) {
            throw new TestFailureException("cannot read expected rows " + resource + ": " + e.getMessage());
        }
    }

    public boolean anyOrderEquals(List<Map<String, String>> actual, List<Map<String, String>> expected) {
        return canonical(actual).stream().sorted().toList()
                .equals(canonical(expected).stream().sorted().toList());
    }

    public boolean orderedEquals(List<Map<String, String>> actual, List<Map<String, String>> expected) {
        return canonical(actual).equals(canonical(expected));
    }

    private static List<String> canonical(List<Map<String, String>> rows) {
        return rows.stream().map(row -> row.entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .map(entry -> entry.getKey() + "=" + entry.getValue())
                        .reduce((left, right) -> left + "&" + right)
                        .orElse(""))
                .toList();
    }
}
