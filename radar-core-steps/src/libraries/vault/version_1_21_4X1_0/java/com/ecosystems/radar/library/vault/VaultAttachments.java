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

package com.ecosystems.radar.library.vault;

import com.ecosystems.radar.step.model.Attachment;
import java.util.List;
import java.util.Map;

/** Attachments describing Vault state at a failure. */
public final class VaultAttachments {
    private VaultAttachments() {
    }

    public static List<Attachment> state(String path, Object... pairs) {
        StringBuilder body = new StringBuilder("{");
        body.append("\"path\":").append(quote(path));
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            body.append(',').append(quote(String.valueOf(pairs[i]))).append(':').append(value(pairs[i + 1]));
        }
        body.append('}');
        return List.of(Attachment.text("vault", "json", body.toString()));
    }

    private static String value(Object value) {
        if (value == null) return "null";
        if (value instanceof Number || value instanceof Boolean) return String.valueOf(value);
        if (value instanceof Map<?, ?> map) {
            StringBuilder out = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) out.append(',');
                first = false;
                out.append(quote(String.valueOf(entry.getKey()))).append(':').append(value(entry.getValue()));
            }
            return out.append('}').toString();
        }
        return quote(String.valueOf(value));
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\"";
    }
}
