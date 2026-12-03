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

package com.ecosystems.radar.facility.graphql;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Shared GraphQL response assertions used by assertion ScanStep classes. */
@Service
@RequiredArgsConstructor
public class GraphqlAssertionsService {

    private final ObjectMapper mapper;

    public JsonNode response(ScanContext context) {
        if (context.body() == null) {
            throw new TestFailureException("no GraphQL response recorded; run a query/mutation first");
        }
        if (!(context.body() instanceof JsonNode response)) {
            throw new TestFailureException("step body is not a GraphQL response");
        }
        return response;
    }

    public JsonNode data(ScanContext context) {
        JsonNode data = response(context).path("data");
        if (data.isMissingNode() || data.isNull()) {
            throw new TestFailureException("GraphQL response has no data");
        }
        return data;
    }

    public void noErrors(ScanContext context) {
        JsonNode errors = response(context).path("errors");
        boolean hasErrors = !errors.isMissingNode() && !errors.isNull()
                && (!errors.isArray() || !errors.isEmpty());
        if (hasErrors) {
            throw new TestFailureException("GraphQL response contains errors: " + errors);
        }
    }

    public void fieldNotEmpty(ScanContext context, String field) {
        JsonNode value = at(data(context), field);
        if (value.isMissingNode() || value.isNull()
                || (value.isTextual() && value.asText().isBlank())
                || (value.isContainerNode() && value.isEmpty())) {
            throw new TestFailureException("expected response field \"" + field + "\" to be non-empty");
        }
    }

    public void fieldEqualsRequestField(ScanContext context, String field, String requestField) {
        JsonNode responseValue = at(data(context), field);
        JsonNode request = requestVariables(context);
        JsonNode requestValue = at(request, requestField);
        if (requestValue.isMissingNode()) {
            requestValue = at(request, "request." + requestField);
        }
        if (requestValue.isMissingNode()) {
            throw new TestFailureException("request field \"" + requestField + "\" not found in variables");
        }
        if (!sameValue(responseValue, requestValue)) {
            throw new TestFailureException("expected response field \"" + field + "\" to equal request field \""
                    + requestField + "\": expected " + requestValue + " but was " + responseValue);
        }
    }

    public void fieldEqualsValue(ScanContext context, String field, String expected) {
        JsonNode value = at(data(context), field);
        if (value.isMissingNode() || !value.asText().equals(expected)) {
            throw new TestFailureException("expected response field \"" + field + "\" to equal \""
                    + expected + "\" but was " + value);
        }
    }

    public void fieldEqualsNumber(ScanContext context, String field, String expected) {
        JsonNode value = at(data(context), field);
        if (value.isMissingNode()) {
            throw new TestFailureException("response field \"" + field + "\" is missing");
        }
        double actual = value.isNumber() ? value.asDouble() : Double.parseDouble(value.asText());
        double expectedNumber;
        try {
            expectedNumber = Double.parseDouble(expected);
        } catch (NumberFormatException e) {
            throw new TestFailureException("invalid expected number: " + expected);
        }
        if (Double.compare(actual, expectedNumber) != 0) {
            throw new TestFailureException("expected response field \"" + field + "\" to equal number "
                    + expected + " but was " + value);
        }
    }

    private JsonNode requestVariables(ScanContext context) {
        Object variables = context.headers().get("variables");
        if (variables == null) {
            throw new TestFailureException("no request variables recorded for assertion");
        }
        return variables instanceof JsonNode node ? node : mapper.valueToTree(variables);
    }

    private static boolean sameValue(JsonNode left, JsonNode right) {
        if (left.isMissingNode() || right.isMissingNode()) {
            return false;
        }
        if (left.isNumber() && right.isNumber()) {
            return Double.compare(left.asDouble(), right.asDouble()) == 0;
        }
        if (left.isBoolean() && right.isBoolean()) {
            return left.asBoolean() == right.asBoolean();
        }
        return left.asText().equals(right.asText());
    }

    /** Resolves dot paths with optional array indices, e.g. findOperatingMode[0].name. */
    private static JsonNode at(JsonNode root, String path) {
        if (path == null || path.isBlank()) {
            return MissingNode.getInstance();
        }
        JsonNode current = root;
        for (String part : path.split("\\.")) {
            String name = part;
            Integer index = null;
            int open = part.indexOf('[');
            if (open >= 0 && part.endsWith("]")) {
                name = part.substring(0, open);
                try {
                    index = Integer.parseInt(part.substring(open + 1, part.length() - 1));
                } catch (NumberFormatException e) {
                    return MissingNode.getInstance();
                }
            }
            current = current.path(name);
            if (index != null) {
                current = current.path(index);
            }
        }
        return current;
    }
}
