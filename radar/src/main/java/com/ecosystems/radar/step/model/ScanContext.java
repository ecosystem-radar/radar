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

package com.ecosystems.radar.step.model;

import org.springframework.lang.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Camel-like step context: body and headers are carried from one step to the
 * next; parameters are the captures of the current step definition.
 */
public class ScanContext {

    @Nullable
    private Object body;
    private final Map<String, Object> headers = new LinkedHashMap<>();
    private Map<String, String> parameters = Map.of();

    public Object body() {
        return body;
    }

    public void setBody(Object body) {
        this.body = body;
    }

    public Map<String, Object> headers() {
        return headers;
    }

    public Map<String, String> parameters() {
        return parameters;
    }

    public void setParameters(Map<String, String> parameters) {
        this.parameters = parameters;
    }
}
