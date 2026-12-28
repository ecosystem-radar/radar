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

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.step.model.ScanContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Parameter and operation facade for the vault steps. */
@Service
@RequiredArgsConstructor
public class VaultStepSupport {

    private final VaultClientService client;

    public String require(ScanContext context, String name) {
        String value = context.parameters().get(name);
        if (value == null || value.isBlank()) {
            throw new TestFailureException("missing step parameter: " + name);
        }
        return value;
    }

    public StepExecutionResultData status(ScanContext context, String connection) {
        return client.status(context, connection);
    }

    public StepExecutionResultData write(ScanContext context, String path, String resource, String connection) {
        return client.write(context, path, resource, connection);
    }

    public StepExecutionResultData read(ScanContext context, String path, String connection) {
        return client.read(context, path, connection);
    }

    public StepExecutionResultData readVersion(ScanContext context, String path, String version, String connection) {
        return client.readVersion(context, path, version, connection);
    }

    public StepExecutionResultData delete(ScanContext context, String path, String connection) {
        return client.delete(context, path, connection);
    }

    public StepExecutionResultData list(ScanContext context, String prefix, String connection) {
        return client.list(context, prefix, connection);
    }

    public StepExecutionResultData assertExists(ScanContext context, String path, String connection, boolean expected) {
        return client.assertExists(context, path, connection, expected);
    }

    public StepExecutionResultData waitFor(ScanContext context, String path, String seconds, String connection) {
        return client.waitFor(context, path, seconds, connection);
    }
}
