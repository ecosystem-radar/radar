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

package com.ecosystems.radar.library.json;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.step.model.HttpResponseAttachments;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class JsonAssertionsService {

    private final ObjectMapper mapper;
    private final TestStepResourcesRepository resources;

    public JsonNode body(ScanContext context) {
        Object body = context.body();
        if (body instanceof JsonNode node) return node;
        if (body instanceof String text) {
            try { return mapper.readTree(text); } catch (IOException e) {
                throw new TestFailureException("body is not valid JSON: " + e.getMessage());
            }
        }
        if (body == null) throw new TestFailureException("no response body recorded");
        return mapper.valueToTree(body);
    }

    public JsonNode at(JsonNode root, String path) {
        if (path == null || path.isBlank()) return root;
        JsonNode current = root;
        for (String part : path.split("\\.")) {
            String name = part;
            Integer index = null;
            int open = part.indexOf('[');
            if (open >= 0 && part.endsWith("]")) {
                name = part.substring(0, open);
                try { index = Integer.parseInt(part.substring(open + 1, part.length() - 1)); }
                catch (NumberFormatException e) { return mapper.missingNode(); }
            }
            current = current.path(name);
            if (index != null) current = current.path(index);
        }
        return current;
    }

    public StepExecutionResultData equalsResource(ScanContext context, String resource) {
        try {
            JsonNode expected = mapper.readTree(resources.readFile(resource));
            JsonNode actual = body(context);
            if (!actual.equals(expected)) {
                return failure(context, "JSON body does not equal resource '" + resource + "'");
            }
            return StepExecutionResultData.success();
        } catch (IOException e) {
            return failure(context, "cannot read JSON resource '" + resource + "': " + e.getMessage());
        } catch (TestFailureException e) {
            return failure(context, e.getMessage());
        }
    }

    public StepExecutionResultData pathEquals(ScanContext context, String path, String expected) {
        try {
            JsonNode value = at(body(context), path);
            if (value.isMissingNode() || value.isNull() || !value.asText().equals(expected)) {
                return failure(context, "expected JSON path \"" + path + "\" to equal \"" + expected + "\" but was " + value);
            }
            return StepExecutionResultData.success();
        } catch (TestFailureException e) {
            return failure(context, e.getMessage());
        }
    }

    public StepExecutionResultData pathEqualsNumber(ScanContext context, String path, String expected) {
        try {
            JsonNode value = at(body(context), path);
            if (value.isMissingNode() || value.isNull()) {
                return failure(context, "JSON path \"" + path + "\" is missing");
            }
            if (Double.compare(value.asDouble(), Double.parseDouble(expected)) != 0) {
                return failure(context, "expected JSON path \"" + path + "\" to equal number " + expected + " but was " + value);
            }
            return StepExecutionResultData.success();
        } catch (NumberFormatException e) {
            return failure(context, "invalid expected number: " + expected);
        } catch (TestFailureException e) {
            return failure(context, e.getMessage());
        }
    }

    public StepExecutionResultData pathNotEmpty(ScanContext context, String path) {
        try {
            JsonNode value = at(body(context), path);
            if (value.isMissingNode() || value.isNull()
                    || (value.isTextual() && value.asText().isBlank())
                    || (value.isContainerNode() && value.isEmpty())) {
                return failure(context, "expected JSON path \"" + path + "\" to be non-empty");
            }
            return StepExecutionResultData.success();
        } catch (TestFailureException e) {
            return failure(context, e.getMessage());
        }
    }

    public StepExecutionResultData itemCount(ScanContext context, String expected) {
        try {
            JsonNode body = body(context);
            if (!body.isArray()) return failure(context, "response body is not a JSON array");
            int count;
            try { count = Integer.parseInt(expected); }
            catch (NumberFormatException e) { return failure(context, "invalid expected count: " + expected); }
            if (body.size() != count) {
                return failure(context, "expected " + count + " response body items but got " + body.size());
            }
            return StepExecutionResultData.success();
        } catch (TestFailureException e) {
            return failure(context, e.getMessage());
        }
    }

    public StepExecutionResultData itemsAnyOrder(ScanContext context, String resource) {
        try {
            JsonNode expected = mapper.readTree(resources.readFile(resource));
            JsonNode actual = body(context);
            if (!actual.isArray()) return failure(context, "response body is not a JSON array");
            if (!expected.isArray()) return failure(context, "expected resource must be a JSON array");
            List<String> left = new java.util.ArrayList<>();
            List<String> right = new java.util.ArrayList<>();
            actual.forEach(node -> left.add(node.toString()));
            expected.forEach(node -> right.add(node.toString()));
            left.sort(String::compareTo);
            right.sort(String::compareTo);
            if (!left.equals(right)) {
                return failure(context, "response body items do not equal resource '" + resource + "' in any order");
            }
            return StepExecutionResultData.success();
        } catch (TestFailureException e) {
            return failure(context, e.getMessage());
        } catch (IOException e) {
            return failure(context, "cannot read JSON resource '" + resource + "': " + e.getMessage());
        }
    }

    public StepExecutionResultData pathEqualsRequestField(ScanContext context, String path, String requestField) {
        try {
            Object vars = context.headers().get("variables");
            if (vars == null) return failure(context, "no request variables recorded");
            JsonNode request = vars instanceof JsonNode node ? node : mapper.valueToTree(vars);
            JsonNode expected = at(request, requestField);
            if (expected.isMissingNode()) expected = at(request, "request." + requestField);
            if (expected.isMissingNode()) return failure(context, "request field \"" + requestField + "\" not found");
            JsonNode actual = at(body(context), path);
            if (actual.isMissingNode() || !actual.equals(expected)) {
                return failure(context, "expected JSON path \"" + path + "\" to equal request field \"" + requestField
                        + "\": expected " + expected + " but was " + actual);
            }
            return StepExecutionResultData.success();
        } catch (TestFailureException e) {
            return failure(context, e.getMessage());
        }
    }

    private static StepExecutionResultData failure(ScanContext context, String message) {
        return StepExecutionResultData.failure(List.of(message), HttpResponseAttachments.from(context));
    }
}
