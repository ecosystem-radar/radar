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

package com.ecosystems.radar.scansteps.scanstep.sqldatabase.insert.version_1_0_0.service;
import com.ecosystems.radar.scansteps.service.StepDefinitionYamlValuesService;
import com.ecosystems.radar.scansteps.scanstep.sqldatabase.insert.version_1_0_0.repository.SqlDatabaseInsertStepDefinitionRepository;
import com.ecosystems.radar.scansteps.scanstep.sqldatabase.insert.version_1_0_0.model.SqlDatabaseInsertStepDefinition;
import com.ecosystems.radar.scansteps.model.ScanStep;
import com.ecosystems.radar.scansteps.model.StepDefinition;
import com.ecosystems.radar.scansteps.model.ScanContext;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.repository.TestStepResourcesRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * group: database, type: database.
 * Inserts JSON object(s) into a configured PostgreSQL table.
 */
@Service
public class SqlDatabaseInsertStepService implements ScanStep {

    private final SqlDatabaseInsertStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;

    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private final TestStepResourcesRepository resources;
    private final ObjectMapper mapper;

    public SqlDatabaseInsertStepService(TestStepResourcesRepository resources, ObjectMapper mapper, SqlDatabaseInsertStepDefinitionRepository definitionRepository,
                                     StepDefinitionYamlValuesService values) {
        this.resources = resources;
        this.mapper = mapper;
        this.definitionRepository = definitionRepository;
        this.values = values;
    }

    @Override
    public void execute(ScanContext context) {
        String database = context.parameters().get("database");
        String table = context.parameters().get("table");
        String resource = context.parameters().get("resource");

        Map<String, Object> config = resources.variables(database);

        List<JsonNode> rows = readRows(resource);
        try (Connection connection = DriverManager.getConnection(
                String.valueOf(config.get("url")),
                String.valueOf(config.get("username")),
                String.valueOf(config.get("password")))) {
            for (JsonNode row : rows) {
                insertRow(connection, table, row);
            }
        } catch (SQLException e) {
            throw new TestFailureException("database insert failed for " + database + "." + table + ": "
                    + e.getMessage());
        }
        context.headers().put("database", database);
        context.headers().put("table", table);
        context.headers().put("databaseRows", rows.size());
    }

    private List<JsonNode> readRows(String resource) {
        try {
            JsonNode root = mapper.readTree(resources.readFile(resource));
            List<JsonNode> rows = new ArrayList<>();
            if (root.isArray()) {
                root.forEach(rows::add);
            } else if (root.isObject()) {
                rows.add(root);
            } else {
                throw new TestFailureException("database resource must be a JSON object or array: " + resource);
            }
            if (rows.isEmpty()) {
                throw new TestFailureException("database resource contains no rows: " + resource);
            }
            return rows;
        } catch (TestFailureException e) {
            throw e;
        } catch (Exception e) {
            throw new TestFailureException("cannot parse database resource " + resource + ": " + e.getMessage());
        }
    }

    private void insertRow(Connection connection, String table, JsonNode row) throws SQLException {
        if (!row.isObject()) {
            throw new TestFailureException("database row must be a JSON object");
        }
        List<String> columns = new ArrayList<>();
        row.fieldNames().forEachRemaining(name -> {
            requireIdentifier(name, "column");
            columns.add(name);
        });
        if (columns.isEmpty()) {
            throw new TestFailureException("database row has no columns");
        }

        String placeholders = String.join(", ", java.util.Collections.nCopies(columns.size(), "?"));
        String columnSql = String.join(", ", columns.stream().map(c -> "\"" + c + "\"").toList());
        String sql = "INSERT INTO \"" + table + "\" (" + columnSql + ") VALUES (" + placeholders + ")";
        if (columns.contains("id")) {
            sql += " ON CONFLICT (\"id\") DO NOTHING";
        }
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < columns.size(); i++) {
                setValue(statement, i + 1, columns.get(i), row.get(columns.get(i)));
            }
            statement.executeUpdate();
        }
    }

    private void setValue(PreparedStatement statement, int index, String column, JsonNode value)
            throws SQLException {
        if (value == null || value.isNull()) {
            statement.setObject(index, null);
            return;
        }
        if (value.isNumber()) {
            statement.setObject(index, value.numberValue());
            return;
        }
        if (value.isBoolean()) {
            statement.setBoolean(index, value.booleanValue());
            return;
        }
        if (value.isTextual()) {
            String text = value.asText();
            if (isTimestampColumn(column)) {
                statement.setTimestamp(index, parseTimestamp(column, text));
            } else {
                statement.setString(index, text);
            }
            return;
        }
        statement.setString(index, value.toString());
    }

    private static boolean isTimestampColumn(String column) {
        return column.endsWith("_date_time") || column.endsWith("_at")
                || column.equals("date") || column.endsWith("_date");
    }

    private static Timestamp parseTimestamp(String column, String text) {
        try {
            return Timestamp.from(Instant.parse(text));
        } catch (DateTimeParseException ignored) {
            // try offset/local below
        }
        try {
            return Timestamp.from(OffsetDateTime.parse(text).toInstant());
        } catch (DateTimeParseException ignored) {
            // try local below
        }
        try {
            return Timestamp.valueOf(LocalDateTime.parse(text));
        } catch (DateTimeParseException e) {
            throw new TestFailureException("cannot parse timestamp column \"" + column + "\": " + text);
        }
    }

    private static void requireIdentifier(String value, String what) {
        if (value == null || !IDENTIFIER.matcher(value).matches()) {
            throw new TestFailureException("invalid SQL " + what + ": " + value);
        }
    }


    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new SqlDatabaseInsertStepDefinition(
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
