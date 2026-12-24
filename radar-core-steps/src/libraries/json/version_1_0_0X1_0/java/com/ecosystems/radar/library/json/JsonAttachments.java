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

import com.ecosystems.radar.step.model.Attachment;
import com.ecosystems.radar.step.model.ScanContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;

/** Attachments describing the JSON assertion state and its HTTP headers. */
public final class JsonAttachments {
    private JsonAttachments() {
    }

    public static List<Attachment> from(ScanContext context) {
        List<Attachment> attachments = new ArrayList<>();
        if (context.body() != null) {
            attachments.add(Attachment.text("body", "json", bodyText(context.body())));
        }
        return attachments;
    }

    private static String bodyText(Object body) {
        if (body instanceof JsonNode node) return node.toString();
        return String.valueOf(body);
    }
}
