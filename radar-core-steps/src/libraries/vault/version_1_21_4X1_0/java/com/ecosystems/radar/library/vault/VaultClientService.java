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
import com.ecosystems.radar.step.model.Attachment;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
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
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Vault KV v2 operations shared by the vault steps. */
@Service
@RequiredArgsConstructor
public class VaultClientService {

    private static final int DEFAULT_TIMEOUT_SECONDS = 30;
    private static final Duration POLL_INTERVAL = Duration.ofMillis(250);

    private final TestStepResourcesRepository resources;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public StepExecutionResultData status(ScanContext context, String connection) {
        VaultConnection config = connection(connection);
        Response response = request(config, "GET", "/v1/sys/health", null);
        if (response.status != 200) {
            return failure("Vault health endpoint returned HTTP " + response.status,
                    VaultAttachments.state("/", "status", response.status, "body", response.raw));
        }
        boolean initialized = response.body.path("initialized").asBoolean(false);
        boolean sealed = response.body.path("sealed").asBoolean(true);
        if (!initialized || sealed) {
            return failure("Vault is not initialized and unsealed (initialized=" + initialized
                    + ", sealed=" + sealed + ")",
                    VaultAttachments.state("/", "initialized", initialized, "sealed", sealed));
        }
        context.setBody(response.body);
        return StepExecutionResultData.success();
    }

    public StepExecutionResultData write(ScanContext context, String path, String resource, String connection) {
        VaultConnection config = connection(connection);
        String secretPath = secretPath(path);
        JsonNode data = resourceJson(resource);
        if (!data.isObject()) {
            throw new TestFailureException("Vault secret resource must contain a JSON object: " + resource);
        }
        ObjectNode payload = mapper.createObjectNode();
        payload.set("data", data);
        Response response = request(config, "POST", dataPath(config, secretPath), payload);
        if (response.status != 200 && response.status != 204) {
            return failure("Vault write failed for secret " + secretPath + " with HTTP " + response.status,
                    VaultAttachments.state(secretPath, "status", response.status, "body", response.raw));
        }
        context.headers().put("vaultPath", secretPath);
        return StepExecutionResultData.success();
    }

    public StepExecutionResultData read(ScanContext context, String path, String connection) {
        return readVersion(context, path, null, connection);
    }

    public StepExecutionResultData readVersion(ScanContext context, String path, String version, String connection) {
        VaultConnection config = connection(connection);
        String secretPath = secretPath(path);
        String query = "";
        Integer parsedVersion = null;
        if (version != null && !version.isBlank()) {
            try {
                parsedVersion = Integer.parseInt(version.trim());
            } catch (NumberFormatException error) {
                throw new TestFailureException("Vault secret version must be an integer: " + version);
            }
            if (parsedVersion < 1) {
                throw new TestFailureException("Vault secret version must be positive: " + version);
            }
            query = "?version=" + parsedVersion;
        }
        Response response = request(config, "GET", dataPath(config, secretPath) + query, null);
        if (response.status == 404) {
            return failure("Vault secret not found: " + secretPath,
                    VaultAttachments.state(secretPath, "status", response.status));
        }
        if (response.status != 200) {
            return failure("Vault read failed for secret " + secretPath + " with HTTP " + response.status,
                    VaultAttachments.state(secretPath, "status", response.status, "body", response.raw));
        }
        JsonNode data = response.body.path("data").path("data");
        if (!data.isObject()) {
            return failure("Vault secret has no KV v2 data: " + secretPath,
                    VaultAttachments.state(secretPath, "body", response.raw));
        }
        context.setBody(data);
        context.headers().put("vaultPath", secretPath);
        if (parsedVersion != null) {
            context.headers().put("vaultVersion", parsedVersion);
        } else if (response.body.path("data").path("metadata").has("version")) {
            context.headers().put("vaultVersion", response.body.path("data").path("metadata").path("version").asInt());
        }
        return StepExecutionResultData.success();
    }

    public StepExecutionResultData delete(ScanContext context, String path, String connection) {
        VaultConnection config = connection(connection);
        String secretPath = secretPath(path);
        Response response = request(config, "DELETE", metadataPath(config, secretPath), null);
        if (response.status == 404 || response.status == 200 || response.status == 204) {
            context.headers().remove("vaultPath");
            return StepExecutionResultData.success();
        }
        return failure("Vault delete failed for secret " + secretPath + " with HTTP " + response.status,
                VaultAttachments.state(secretPath, "status", response.status, "body", response.raw));
    }

    public StepExecutionResultData assertExists(ScanContext context, String path, String connection, boolean expected) {
        VaultConnection config = connection(connection);
        String secretPath = secretPath(path);
        Response response = request(config, "GET", dataPath(config, secretPath), null);
        boolean exists;
        if (response.status == 200) {
            exists = true;
        } else if (response.status == 404) {
            exists = false;
        } else {
            return failure("Vault read failed for secret " + secretPath + " with HTTP " + response.status,
                    VaultAttachments.state(secretPath, "status", response.status, "body", response.raw));
        }
        if (exists != expected) {
            String message = expected
                    ? "Vault secret is missing: " + secretPath
                    : "Vault secret exists but was expected to be missing: " + secretPath;
            return failure(message, VaultAttachments.state(secretPath, "status", response.status));
        }
        return StepExecutionResultData.success();
    }

    public StepExecutionResultData list(ScanContext context, String prefix, String connection) {
        VaultConnection config = connection(connection);
        String normalized = prefix == null ? "" : prefix.trim().replace('\\', '/');
        while (normalized.startsWith("/")) normalized = normalized.substring(1);
        while (normalized.endsWith("/")) normalized = normalized.substring(0, normalized.length() - 1);
        String target = metadataPath(config, normalized);
        if (!normalized.isEmpty()) target += "/";
        Response response = request(config, "GET", target + "?list=true", null);
        if (response.status == 404) {
            context.setBody(mapper.createArrayNode());
            return StepExecutionResultData.success();
        }
        if (response.status != 200) {
            return failure("Vault list failed for prefix " + prefix + " with HTTP " + response.status,
                    VaultAttachments.state(prefix, "status", response.status, "body", response.raw));
        }
        JsonNode keys = response.body.path("data").path("keys");
        if (!keys.isArray()) {
            return failure("Vault list response has no keys array for prefix " + prefix,
                    VaultAttachments.state(prefix, "body", response.raw));
        }
        List<String> sorted = new ArrayList<>();
        for (JsonNode key : keys) sorted.add(key.asText());
        sorted.sort(String::compareTo);
        context.setBody(mapper.valueToTree(sorted));
        return StepExecutionResultData.success();
    }

    public StepExecutionResultData waitFor(ScanContext context, String path, String seconds, String connection) {
        VaultConnection config = connection(connection);
        String secretPath = secretPath(path);
        long timeoutSeconds = seconds == null || seconds.isBlank() ? 30 : positiveSeconds(seconds);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);
        while (true) {
            Response response = request(config, "GET", dataPath(config, secretPath), null);
            if (response.status == 200) {
                return StepExecutionResultData.success();
            }
            if (response.status != 404) {
                return failure("Vault read failed while waiting for secret " + secretPath + " with HTTP " + response.status,
                        VaultAttachments.state(secretPath, "status", response.status, "body", response.raw));
            }
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) {
                return failure("timed out after " + timeoutSeconds + " seconds waiting for Vault secret " + secretPath,
                        VaultAttachments.state(secretPath, "seconds", timeoutSeconds));
            }
            try {
                Thread.sleep(Math.min(POLL_INTERVAL.toMillis(),
                        Math.max(1, TimeUnit.NANOSECONDS.toMillis(remaining))));
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new TestFailureException("interrupted while waiting for Vault secret " + secretPath, error);
            }
        }
    }

    private Response request(VaultConnection config, String method, String path, JsonNode body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(config.address + path))
                    .timeout(Duration.ofSeconds(config.timeoutSeconds))
                    .header("Accept", "application/json")
                    .header("X-Vault-Token", config.token);
            if (body == null) {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                builder.header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
            }
            HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            JsonNode parsed = mapper.getNodeFactory().nullNode();
            if (response.body() != null && !response.body().isBlank()) {
                try {
                    parsed = mapper.readTree(response.body());
                } catch (com.fasterxml.jackson.core.JsonProcessingException ignored) {
                    // Keep the raw response as evidence when Vault returns non-JSON.
                }
            }
            return new Response(response.statusCode(), parsed, response.body() == null ? "" : response.body());
        } catch (IOException error) {
            throw new TestFailureException("Vault HTTP request failed for " + path + ": " + error.getMessage(), error);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new TestFailureException("Vault HTTP request interrupted for " + path, error);
        }
    }

    private VaultConnection connection(String path) {
        Map<String, Object> data = resources.variables(path);
        String address = text(data.get("address"));
        if (address == null || address.isBlank()) {
            throw new TestFailureException("Vault connection requires address: " + path);
        }
        address = address.trim();
        while (address.endsWith("/")) address = address.substring(0, address.length() - 1);
        URI uri;
        try {
            uri = URI.create(address);
        } catch (IllegalArgumentException error) {
            throw new TestFailureException("invalid Vault address in " + path + ": " + address, error);
        }
        if (uri.getScheme() == null || !(uri.getScheme().equalsIgnoreCase("http")
                || uri.getScheme().equalsIgnoreCase("https")) || uri.getHost() == null) {
            throw new TestFailureException("invalid Vault address in " + path + ": " + address);
        }
        String token = text(data.get("token"));
        if (token == null || token.isBlank()) {
            throw new TestFailureException("Vault connection requires token: " + path);
        }
        String mount = text(data.get("mount"));
        if (mount == null || mount.isBlank()) {
            mount = "secret";
        }
        mount = mount.trim().replace('\\', '/');
        while (mount.startsWith("/")) mount = mount.substring(1);
        while (mount.endsWith("/")) mount = mount.substring(0, mount.length() - 1);
        if (mount.isBlank()) {
            throw new TestFailureException("Vault connection mount is blank: " + path);
        }
        int timeout = DEFAULT_TIMEOUT_SECONDS;
        Object timeoutValue = data.get("timeoutSeconds");
        if (timeoutValue != null && !String.valueOf(timeoutValue).isBlank()) {
            try {
                timeout = Integer.parseInt(String.valueOf(timeoutValue).trim());
            } catch (NumberFormatException error) {
                throw new TestFailureException("invalid Vault timeoutSeconds in " + path + ": " + timeoutValue, error);
            }
            if (timeout < 1) {
                throw new TestFailureException("Vault timeoutSeconds must be positive: " + path);
            }
        }
        return new VaultConnection(address, token, mount, timeout);
    }

    private JsonNode resourceJson(String resource) {
        try {
            return mapper.readTree(resources.readFile(resource));
        } catch (IOException error) {
            throw new TestFailureException("cannot parse Vault secret resource " + resource + ": " + error.getMessage(), error);
        }
    }

    private String dataPath(VaultConnection config, String secretPath) {
        return "/v1/" + encodePath(config.mount) + "/data/" + encodePath(secretPath);
    }

    private String metadataPath(VaultConnection config, String secretPath) {
        return "/v1/" + encodePath(config.mount) + "/metadata" + (secretPath.isEmpty() ? "" : "/" + encodePath(secretPath));
    }

    private String secretPath(String value) {
        if (value == null || value.isBlank()) {
            throw new TestFailureException("Vault secret path is required");
        }
        String input = value.trim().replace('\\', '/');
        while (input.startsWith("/")) input = input.substring(1);
        while (input.endsWith("/")) input = input.substring(0, input.length() - 1);
        if (input.isBlank()) {
            throw new TestFailureException("Vault secret path is blank");
        }
        List<String> parts = new ArrayList<>();
        for (String part : input.split("/")) {
            if (part.isEmpty()) continue;
            if (part.equals(".") || part.equals("..")) {
                throw new TestFailureException("invalid Vault secret path: " + value);
            }
            if (part.chars().anyMatch(ch -> ch < 32 || ch == 127)) {
                throw new TestFailureException("Vault secret path contains a control character");
            }
            parts.add(part);
        }
        if (parts.isEmpty()) throw new TestFailureException("Vault secret path is blank: " + value);
        return String.join("/", parts);
    }

    private static String encodePath(String value) {
        List<String> encoded = new ArrayList<>();
        for (String part : value.replace('\\', '/').split("/")) {
            if (part.isEmpty()) continue;
            encoded.add(URLEncoder.encode(part, StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return String.join("/", encoded);
    }

    private static long positiveSeconds(String value) {
        try {
            long seconds = Long.parseLong(value.trim());
            if (seconds < 1) throw new NumberFormatException();
            return seconds;
        } catch (NumberFormatException error) {
            throw new TestFailureException("Vault wait seconds must be a positive integer: " + value);
        }
    }

    private static StepExecutionResultData failure(String message, List<Attachment> attachments) {
        return StepExecutionResultData.failure(message, attachments);
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static final class VaultConnection {
        private final String address;
        private final String token;
        private final String mount;
        private final int timeoutSeconds;

        private VaultConnection(String address, String token, String mount, int timeoutSeconds) {
            this.address = address;
            this.token = token;
            this.mount = mount;
            this.timeoutSeconds = timeoutSeconds;
        }
    }

    private static final class Response {
        private final int status;
        private final JsonNode body;
        private final String raw;

        private Response(int status, JsonNode body, String raw) {
            this.status = status;
            this.body = body;
            this.raw = raw;
        }
    }
}
