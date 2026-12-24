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

package com.ecosystems.radar.step.scanstep.runtime.python.version_3_12_16X1_0.service;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.step.model.Attachment;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.model.ScanStep;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import com.ecosystems.radar.step.scanstep.runtime.python.version_3_12_16X1_0.model.RuntimePythonStepDefinition;
import com.ecosystems.radar.step.scanstep.runtime.python.version_3_12_16X1_0.repository.RuntimePythonStepDefinitionRepository;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RuntimePythonStepService implements ScanStep {

    private final TestStepResourcesRepository resources;
    private final RuntimePythonStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String runtimeUrl = System.getenv("RADAR_RUNTIME_URL");
        if (runtimeUrl == null || runtimeUrl.isBlank()) {
            throw new TestFailureException("feature runtime is not available");
        }
        String scripts = context.parameters().get("scripts");
        String entrypoint = context.parameters().get("entrypoint");
        Map<String, String> files = resources.readTree(scripts);
        if (files.isEmpty()) throw new TestFailureException("python script directory is empty: " + scripts);
        try {
            String url = runtimeUrl.endsWith("/")
                    ? runtimeUrl.substring(0, runtimeUrl.length() - 1) : runtimeUrl;
            String target = url + "/execute?entrypoint=" + encode(entrypoint)
                    + "&timeoutSeconds=60&args=" + encode("[]");
            HttpResponse<byte[]> response = http.send(HttpRequest.newBuilder(URI.create(target))
                    .timeout(Duration.ofSeconds(90))
                    .header("Content-Type", "application/zip")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(zip(files))).build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            JsonNode body = json.readTree(response.body());
            if (response.statusCode() != 200) {
                throw new TestFailureException("runtime returned HTTP " + response.statusCode()
                        + ": " + body.path("error").asText());
            }
            int exitCode = body.path("exitCode").asInt(0);
            String stdout = body.path("stdout").asText("");
            String stderr = body.path("stderr").asText("");
            context.setBody(stdout);
            context.headers().put("runtimeExitCode", String.valueOf(exitCode));
            context.headers().put("runtimeStderr", stderr);
            if (exitCode != 0) {
                return StepExecutionResultData.failure("runtime script failed with exit code " + exitCode
                        + (stderr.isBlank() ? "" : ": " + stderr), attachments(context));
            }
        } catch (TestFailureException error) {
            throw error;
        } catch (Exception error) {
            throw new TestFailureException("runtime execution failed: " + error.getMessage(), error);
        }
        return StepExecutionResultData.success();
    }

    private static List<Attachment> attachments(ScanContext context) {
        List<Attachment> attachments = new ArrayList<>();
        if (context.body() != null) {
            attachments.add(Attachment.text("body", "txt", String.valueOf(context.body())));
        }
        StringBuilder text = new StringBuilder();
        context.headers().forEach((name, value) -> {
            if (!name.startsWith("runtime")) return;
            if (text.length() > 0) text.append('\n');
            text.append(name).append(": ").append(String.valueOf(value));
        });
        if (text.length() > 0) {
            attachments.add(Attachment.text("headers", "txt", text.toString()));
        }
        return attachments;
    }

    private static byte[] zip(Map<String, String> files) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ZipOutputStream archive = new ZipOutputStream(buffer)) {
            for (Map.Entry<String, String> file : files.entrySet()) {
                archive.putNextEntry(new ZipEntry(file.getKey()));
                archive.write(file.getValue().getBytes(StandardCharsets.UTF_8));
                archive.closeEntry();
            }
        }
        return buffer.toByteArray();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new RuntimePythonStepDefinition(
                values.text(data, "name"), values.text(data, "type"),
                values.text(data, "group"), values.text(data, "description"),
                values.texts(data.get("stepDefinition")), values.parameters(data.get("parameters")),
                values.text(data, "package"), values.text(data, "version"));
    }
}
