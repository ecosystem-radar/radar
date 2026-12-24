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

import com.ecosystems.radar.step.model.Attachment;
import com.ecosystems.radar.step.model.ScanContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Attachments describing the HTTP response held in a scan context. */
public final class HttpResponseAttachments {
    private HttpResponseAttachments() {
    }

    public static List<Attachment> from(ScanContext context) {
        List<Attachment> attachments = new ArrayList<>();
        Map<?, ?> responseHeaders = headers(context.headers().get("httpResponseHeaders"));
        Map<?, ?> requestHeaders = headers(context.headers().get("httpRequestHeaders"));
        Object status = context.headers().get("httpStatus");
        if (status != null) {
            attachments.add(Attachment.text("status", "txt", String.valueOf(status)));
        }
        if (context.body() instanceof byte[] bytes) {
            attachments.add(Attachment.of("body", bodyType(responseHeaders), bytes));
        } else if (context.body() != null) {
            attachments.add(Attachment.text("body", bodyType(responseHeaders), bodyText(context.body())));
        }
        if (responseHeaders != null) {
            attachments.add(Attachment.text("headers", "txt", headerText(responseHeaders)));
        }
        Object cookie = header(responseHeaders, "set-cookie");
        if (cookie == null) cookie = header(requestHeaders, "cookie");
        if (cookie != null) {
            attachments.add(Attachment.text("cookie", "txt", String.valueOf(cookie)));
        }
        return attachments;
    }

    private static String bodyText(Object body) {
        if (body instanceof JsonNode node) return node.toString();
        return String.valueOf(body);
    }

    private static String bodyType(Map<?, ?> headers) {
        Object contentType = header(headers, "content-type");
        String value = contentType == null ? "" : String.valueOf(contentType).toLowerCase();
        if (value.contains("text/html")) return "html";
        if (value.contains("json")) return "json";
        if (value.contains("xml")) return "xml";
        if (value.contains("image/png")) return "png";
        if (value.contains("image/jpeg")) return "jpeg";
        return "txt";
    }

    private static String headerText(Map<?, ?> headers) {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<?, ?> entry : headers.entrySet()) {
            if (text.length() > 0) text.append('\n');
            text.append(entry.getKey()).append(": ").append(String.valueOf(entry.getValue()));
        }
        return text.toString();
    }

    private static Object header(Map<?, ?> headers, String name) {
        if (headers == null) return null;
        for (Map.Entry<?, ?> entry : headers.entrySet()) {
            if (entry.getKey() != null && String.valueOf(entry.getKey()).equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static Map<?, ?> headers(Object value) {
        return value instanceof Map<?, ?> map ? map : null;
    }
}
