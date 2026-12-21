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

package com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0;

import java.util.ArrayDeque;
import java.util.Deque;

/** Validates paths that are mapped under the FTP server's shared root. */
public final class FtpServerPaths {
    private FtpServerPaths() {
    }

    public static String remote(String value) {
        String input = value == null ? "" : value.replace('\\', '/').trim();
        if (input.isEmpty()) {
            throw new IllegalArgumentException("ftp-server file path is required");
        }
        Deque<String> parts = new ArrayDeque<>();
        for (String part : input.split("/")) {
            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part)) {
                throw new IllegalArgumentException("ftp-server file path cannot contain '..': " + value);
            }
            if (part.chars().anyMatch(ch -> ch < 32 || ch == 127)) {
                throw new IllegalArgumentException("ftp-server file path contains a control character: " + value);
            }
            parts.add(part);
        }
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("ftp-server file path is blank: " + value);
        }
        return String.join("/", parts);
    }
}
