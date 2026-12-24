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

package com.ecosystems.radar.library.chromium;

import com.ecosystems.radar.step.model.Attachment;
import com.ecosystems.radar.step.model.ScanContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Attachments describing the Chromium page captured by open. */
public final class ChromiumAttachments {
    private ChromiumAttachments() {
    }

    public static List<Attachment> from(ScanContext context) {
        List<Attachment> attachments = new ArrayList<>();
        if (context.headers().get("chromiumUrl") != null && context.body() != null) {
            attachments.add(Attachment.text("body", "html", String.valueOf(context.body())));
        }
        String headers = headerText(context.headers());
        if (!headers.isBlank()) {
            attachments.add(Attachment.text("headers", "txt", headers));
        }
        return attachments;
    }

    private static String headerText(Map<String, Object> headers) {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, Object> entry : headers.entrySet()) {
            if (!entry.getKey().startsWith("chromium")) continue;
            if (text.length() > 0) text.append('\n');
            text.append(entry.getKey()).append(": ").append(String.valueOf(entry.getValue()));
        }
        return text.toString();
    }
}
