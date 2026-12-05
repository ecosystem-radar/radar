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

package com.ecosystems.radar.scansteps.scanstep.graphql.querypoll.version_1_0_0.service;
import com.ecosystems.radar.scansteps.service.StepDefinitionYamlValuesService;
import com.ecosystems.radar.scansteps.scanstep.graphql.querypoll.version_1_0_0.repository.GraphqlQueryPollStepDefinitionRepository;
import com.ecosystems.radar.scansteps.scanstep.graphql.querypoll.version_1_0_0.model.GraphqlQueryPollStepDefinition;
import com.ecosystems.radar.scansteps.model.ScanStep;
import com.ecosystems.radar.scansteps.model.StepDefinition;
import com.ecosystems.radar.scansteps.model.ScanContext;

import com.ecosystems.radar.facility.graphql.GraphqlClientService;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.repository.TestStepResourcesRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * group: graphql, type: query.
 * Polls a query every 5 seconds for up to 60 seconds until data is non-empty.
 */
@Service
public class GraphqlQueryPollStepService implements ScanStep {

    private final GraphqlQueryPollStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;

    private static final Duration INTERVAL = Duration.ofSeconds(5);
    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    private final TestStepResourcesRepository resources;
    private final GraphqlClientService client;

    public GraphqlQueryPollStepService(TestStepResourcesRepository resources, GraphqlClientService client, GraphqlQueryPollStepDefinitionRepository definitionRepository,
                                       StepDefinitionYamlValuesService values) {
        this.resources = resources;
        this.client = client;
        this.definitionRepository = definitionRepository;
        this.values = values;
    }

    @Override
    public void execute(ScanContext context) {
        String variablesPath = context.parameters().get("graphql-parameters-filename");
        String queryPath = context.parameters().get("graphql-query-filename");
        Map<String, Object> variables = resources.variables(variablesPath);
        String query = resources.readFile(queryPath);

        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        RuntimeException lastFailure = null;
        while (true) {
            try {
                JsonNode response = client.execute(query, variables);
                if (hasNonEmptyData(response)) {
                    context.setBody(response);
                    context.headers().put("variables", variables);
                    context.headers().put("query", query);
                    context.headers().put("operation", "query-poll");
                    return;
                }
            } catch (RuntimeException e) {
                lastFailure = e;
            }
            if (System.nanoTime() >= deadline) {
                break;
            }
            try {
                Thread.sleep(INTERVAL.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new TestFailureException("interrupted while polling GraphQL query");
            }
        }
        String suffix = lastFailure == null ? "last result was empty"
                : "last error: " + lastFailure.getMessage();
        throw new TestFailureException("timed out after " + TIMEOUT.toSeconds()
                + "s waiting for a non-empty GraphQL result; " + suffix);
    }

    private static boolean hasNonEmptyData(JsonNode response) {
        JsonNode data = response.path("data");
        if (data.isMissingNode() || data.isNull() || !data.isObject()) {
            return false;
        }
        var fields = data.fields();
        while (fields.hasNext()) {
            JsonNode value = fields.next().getValue();
            if (value.isArray() && !value.isEmpty()) {
                return true;
            }
            if (value.isObject() && !value.isEmpty()) {
                return true;
            }
            if (value.isTextual() && !value.asText().isBlank()) {
                return true;
            }
            if (value.isNumber() || value.isBoolean()) {
                return true;
            }
        }
        return false;
    }


    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new GraphqlQueryPollStepDefinition(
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
