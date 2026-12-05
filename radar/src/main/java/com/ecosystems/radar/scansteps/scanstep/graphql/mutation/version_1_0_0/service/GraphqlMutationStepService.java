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

package com.ecosystems.radar.scansteps.scanstep.graphql.mutation.version_1_0_0.service;
import com.ecosystems.radar.scansteps.service.StepDefinitionYamlValuesService;
import com.ecosystems.radar.scansteps.scanstep.graphql.mutation.version_1_0_0.repository.GraphqlMutationStepDefinitionRepository;
import com.ecosystems.radar.scansteps.scanstep.graphql.mutation.version_1_0_0.model.GraphqlMutationStepDefinition;
import com.ecosystems.radar.scansteps.model.ScanStep;
import com.ecosystems.radar.scansteps.model.StepDefinition;
import com.ecosystems.radar.scansteps.model.ScanContext;

import com.ecosystems.radar.facility.graphql.GraphqlClientService;
import com.ecosystems.radar.scansteps.repository.TestStepResourcesRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.springframework.stereotype.Service;

/** group: graphql, type: mutation. Executes tests/resources/<query> with <parameters>. */
@Service
public class GraphqlMutationStepService implements ScanStep {

    private final GraphqlMutationStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;

    private final TestStepResourcesRepository resources;
    private final GraphqlClientService client;

    public GraphqlMutationStepService(TestStepResourcesRepository resources, GraphqlClientService client, GraphqlMutationStepDefinitionRepository definitionRepository,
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
        JsonNode response = client.execute(query, variables);
        context.setBody(response);
        context.headers().put("variables", variables);
        context.headers().put("query", query);
        context.headers().put("operation", "mutation");
    }


    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new GraphqlMutationStepDefinition(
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
