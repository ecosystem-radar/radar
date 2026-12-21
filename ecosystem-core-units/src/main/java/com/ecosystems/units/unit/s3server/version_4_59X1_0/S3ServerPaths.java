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

package com.ecosystems.units.unit.s3server.version_4_59X1_0;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.regex.Pattern;

/** Validates bucket names and object keys mapped into the unit's seed tree. */
public final class S3ServerPaths {
    private static final Pattern BUCKET = Pattern.compile("^[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]$");

    private S3ServerPaths() {
    }

    public static String bucket(String value) {
        String bucket = value == null ? "" : value.trim();
        if (!BUCKET.matcher(bucket).matches() || bucket.contains("..")
                || bucket.contains(".-") || bucket.contains("-.")
                || bucket.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
            throw new IllegalArgumentException("invalid S3 bucket name: " + value);
        }
        return bucket;
    }

    public static String key(String value) {
        String input = value == null ? "" : value.replace('\\', '/').trim();
        if (input.isEmpty()) {
            throw new IllegalArgumentException("S3 object key is required");
        }
        Deque<String> parts = new ArrayDeque<>();
        for (String part : input.split("/")) {
            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part)) {
                throw new IllegalArgumentException("S3 object key cannot contain '..': " + value);
            }
            if (part.chars().anyMatch(ch -> ch < 32 || ch == 127)) {
                throw new IllegalArgumentException("S3 object key contains a control character: " + value);
            }
            parts.add(part);
        }
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("S3 object key is blank: " + value);
        }
        return String.join("/", parts);
    }
}
