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

package com.ecosystems.radar.step.scanstep.postgresql.read.version_17X1_0.service;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.library.postgresql.PostgresSupport;
import com.ecosystems.radar.library.postgresql.PostgresAttachments;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.model.ScanStep;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import com.ecosystems.radar.step.scanstep.postgresql.read.version_17X1_0.model.SqlDatabaseReadStepDefinition;
import com.ecosystems.radar.step.scanstep.postgresql.read.version_17X1_0.repository.SqlDatabaseReadStepDefinitionRepository;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** group: database, type: database. Reads a row and asserts a column value. */
@Service
@RequiredArgsConstructor
public class SqlDatabaseReadStepService implements ScanStep {

    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private final TestStepResourcesRepository resources;
    private final SqlDatabaseReadStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String database = context.parameters().get("database");
        String table = context.parameters().get("table");
        String field = context.parameters().get("field");
        String expected = context.parameters().get("value");
        requireIdentifier(table, "table");
        requireIdentifier(field, "field");
        Map<String, Object> config = resources.variables(database);
        String sql = "SELECT 1 FROM \"" + table + "\" WHERE CAST(\"" + field + "\" AS TEXT) = ? LIMIT 1";
        try (Connection connection = PostgresSupport.connect(config);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, expected);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return StepExecutionResultData.failure("no row in " + table + " where "
                            + field + " equals " + expected,
                    PostgresAttachments.query(database, table, field, expected, "equals"));
                }
            }
        } catch (SQLException e) {
            throw new TestFailureException("database read failed for " + table + "." + field + ": "
                    + e.getMessage(), e);
        }
        context.headers().put("database", database);
        context.headers().put("table", table);
        context.headers().put("field", field);
        context.headers().put("value", expected);
        return StepExecutionResultData.success();
    }

    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new SqlDatabaseReadStepDefinition(
                values.text(data, "name"),
                values.text(data, "type"),
                values.text(data, "group"),
                values.text(data, "description"),
                values.texts(data.get("stepDefinition")),
                values.parameters(data.get("parameters")),
                values.text(data, "package"),
                values.text(data, "version"));
    }

    private static void requireIdentifier(String value, String what) {
        if (value == null || !IDENTIFIER.matcher(value).matches()) {
            throw new TestFailureException("invalid SQL " + what + ": " + value);
        }
    }
}
