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

package com.ecosystems.radar.scansteps.scanstep.sqldatabase.clean.version_1_0_0.service;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.ecosystems.radar.scansteps.model.ScanStep;
import com.ecosystems.radar.scansteps.model.StepDefinition;
import com.ecosystems.radar.scansteps.repository.TestStepResourcesRepository;
import com.ecosystems.radar.scansteps.scanstep.sqldatabase.clean.version_1_0_0.model.SqlDatabaseCleanStepDefinition;
import com.ecosystems.radar.scansteps.scanstep.sqldatabase.clean.version_1_0_0.repository.SqlDatabaseCleanStepDefinitionRepository;
import com.ecosystems.radar.scansteps.service.StepDefinitionYamlValuesService;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SqlDatabaseCleanStepService implements ScanStep {

    private final TestStepResourcesRepository resources;
    private final SqlDatabaseCleanStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;

    @Override
    public void execute(ScanContext context) {
        String database = context.parameters().get("database");
        Map<String, Object> config = resources.variables(database);
        try (Connection connection = DriverManager.getConnection(
                String.valueOf(config.get("url")),
                String.valueOf(config.get("username")),
                String.valueOf(config.get("password")));
             Statement statement = connection.createStatement()) {
            List<String> tables = new ArrayList<>();
            try (ResultSet result = statement.executeQuery(
                    "SELECT tablename FROM pg_tables WHERE schemaname = 'public'")) {
                while (result.next()) {
                    tables.add(result.getString(1));
                }
            }
            if (!tables.isEmpty()) {
                String target = tables.stream()
                        .map(table -> "\"" + table.replace("\"", "\"\"") + "\"")
                        .collect(Collectors.joining(", "));
                statement.execute("TRUNCATE TABLE " + target + " RESTART IDENTITY CASCADE");
            }
        } catch (SQLException e) {
            throw new TestFailureException("database clean failed: " + e.getMessage());
        }
        context.headers().put("database", database);
    }

    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new SqlDatabaseCleanStepDefinition(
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
