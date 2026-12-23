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

package com.ecosystems.radar.library.postgresql;

import com.ecosystems.radar.step.model.Attachment;
import java.util.List;

/** Attachments describing the SQL query that produced a logical failure. */
public final class PostgresAttachments {
    private PostgresAttachments() {
    }

    public static List<Attachment> query(String database, String table, String field, String value, String match) {
        return List.of(Attachment.text("query", "json", object(
                "database", database,
                "table", table,
                "field", field,
                "value", value,
                "match", match)));
    }

    private static String object(Object... pairs) {
        StringBuilder text = new StringBuilder("{");
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            if (i > 0) text.append(',');
            text.append(value(pairs[i])).append(':').append(value(pairs[i + 1]));
        }
        return text.append('}').toString();
    }

    private static String value(Object value) {
        if (value == null) return "null";
        String text = String.valueOf(value)
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
        return "\"" + text + "\"";
    }
}
