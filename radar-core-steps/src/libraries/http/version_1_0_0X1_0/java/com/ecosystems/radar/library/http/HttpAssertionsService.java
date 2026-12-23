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

package com.ecosystems.radar.library.http;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.step.model.HttpResponseAttachments;
import com.ecosystems.radar.step.model.ScanContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class HttpAssertionsService {

    public StepExecutionResultData statusEquals(ScanContext context, String expected) {
        Object actual = context.headers().get("httpStatus");
        if (actual == null) {
            return failure(context, "no HTTP response recorded; run an HTTP step first");
        }
        int expectedStatus;
        try {
            expectedStatus = Integer.parseInt(expected);
        } catch (NumberFormatException e) {
            return failure(context, "invalid expected HTTP status: " + expected);
        }
        if (((Number) actual).intValue() != expectedStatus) {
            return failure(context, "expected HTTP status " + expectedStatus + " but was " + actual);
        }
        return StepExecutionResultData.success();
    }

    public StepExecutionResultData fieldEquals(ScanContext context, String field, String expected) {
        Object body = context.body();
        if (!(body instanceof JsonNode node)) {
            return failure(context, "no HTTP JSON body recorded");
        }
        JsonNode value = at(node, field);
        if (value.isMissingNode() || !value.asText().equals(expected)) {
            return failure(context, "expected HTTP response field \"" + field
                    + "\" to equal \"" + expected + "\" but was " + value);
        }
        return StepExecutionResultData.success();
    }

    public StepExecutionResultData headerEquals(ScanContext context, String name, String expected) {
        Object headers = context.headers().get("httpResponseHeaders");
        if (!(headers instanceof Map<?, ?> map)) {
            return failure(context, "no HTTP response headers recorded");
        }
        Object actual = map.get(name.toLowerCase());
        if (actual == null || !String.valueOf(actual).equals(expected)) {
            return failure(context, "expected HTTP response header \"" + name
                    + "\" to equal \"" + expected + "\" but was " + actual);
        }
        return StepExecutionResultData.success();
    }

    private static StepExecutionResultData failure(ScanContext context, String message) {
        return StepExecutionResultData.failure(List.of(message), HttpResponseAttachments.from(context));
    }

    private static JsonNode at(JsonNode root, String path) {
        JsonNode current = root;
        if (path == null || path.isBlank()) {
            return current;
        }
        for (String part : path.split("\\.")) {
            String name = part;
            Integer index = null;
            int open = part.indexOf('[');
            if (open >= 0 && part.endsWith("]")) {
                name = part.substring(0, open);
                try {
                    index = Integer.parseInt(part.substring(open + 1, part.length() - 1));
                } catch (NumberFormatException e) {
                    return current.path("__missing__");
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
