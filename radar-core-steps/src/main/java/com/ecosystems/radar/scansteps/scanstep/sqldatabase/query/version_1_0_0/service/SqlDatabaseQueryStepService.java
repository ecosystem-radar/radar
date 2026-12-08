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

package com.ecosystems.radar.scansteps.scanstep.sqldatabase.query.version_1_0_0.service;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.ecosystems.radar.scansteps.model.ScanStep;
import com.ecosystems.radar.scansteps.model.StepDefinition;
import com.ecosystems.radar.scansteps.repository.TestStepResourcesRepository;
import com.ecosystems.radar.scansteps.scanstep.sqldatabase.query.version_1_0_0.model.SqlDatabaseQueryStepDefinition;
import com.ecosystems.radar.scansteps.scanstep.sqldatabase.query.version_1_0_0.repository.SqlDatabaseQueryStepDefinitionRepository;
import com.ecosystems.radar.scansteps.scanstep.sqldatabase.query.version_1_0_0.support.SqlDatabaseQuerySupport;
import com.ecosystems.radar.scansteps.service.StepDefinitionYamlValuesService;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SqlDatabaseQueryStepService implements ScanStep {

    private final TestStepResourcesRepository resources;
    private final ObjectMapper mapper;
    private final SqlDatabaseQueryStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;

    @Override
    public void execute(ScanContext context) {
        String database = context.parameters().get("database");
        String table = context.parameters().get("table");
        String resource = context.parameters().get("resource");
        Map<String, Object> config = resources.variables(database);
        String sql = resources.readFile(resource).trim();
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(
                String.valueOf(config.get("url")),
                String.valueOf(config.get("username")),
                String.valueOf(config.get("password")));
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            ResultSetMetaData meta = result.getMetaData();
            while (result.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    row.put(meta.getColumnLabel(i), result.getObject(i));
                }
                rows.add(row);
            }
        } catch (SQLException e) {
            throw new TestFailureException("SQL query failed for " + table + ": " + e.getMessage());
        }
        context.headers().put(SqlDatabaseQuerySupport.ROWS, List.copyOf(rows));
        context.setBody(mapper.valueToTree(rows));
        context.headers().put("database", database);
        context.headers().put("table", table);
    }

    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new SqlDatabaseQueryStepDefinition(
                values.text(data, "name"),
                values.text(data, "type"),
                values.text(data, "group"),
                values.text(data, "description"),
                values.texts(data.get("stepDefinition")),
                values.parameters(data.get("parameters")),
                values.text(data, "package"),
                values.text(data, "version"));
    }
}
