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

package com.ecosystem.radar.project.git;

import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.repository.ProjectEntityRepository;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.yaml.snakeyaml.Yaml;
import com.ecosystems.radar.project.ProjectRepository;

@Service
@RequiredArgsConstructor
public class GitProjectService {

    private static final Logger log = LoggerFactory.getLogger(GitProjectService.class);
    private static final Duration GIT_TIMEOUT = Duration.ofMinutes(3);

    private final ProjectRepository projectFiles;
    private final ProjectEntityRepository projectRepository;
    private final ProjectIntegrationRepository integrationRepository;

    public record CheckoutResult(Path repository, Path radar, Path link, String name, String externalId,
                                 String branch, String radarPath, String email, String url) {
    }

    public CheckoutResult checkoutNew(String requestedName, String requestedId, String email, String url,
                                      String token, String requestedBranch, String requestedRadarPath) {
        if (url.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Git repository URL is required");
        }
        String safeName = safe(requestedName);
        String targetUrl = containerUrl(url);
        Path checkouts = checkoutsRoot();
        Path target = checkouts.resolve(safeName + "-" + UUID.randomUUID().toString().substring(0, 8));
        try {
            Files.createDirectories(checkouts);
            git(null, "clone", "--quiet", authenticatedUrl(targetUrl, token), target.toString());
            git(target, "remote", "set-url", "origin", targetUrl);
            if (requestedBranch != null && !requestedBranch.isBlank()) {
                git(target, "checkout", requestedBranch);
            }
            Map<String, Object> config = readConfig(target);
            if (config.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "radar-config.yaml not found in the repository. Run `radar gitlab-init` in the project, commit it and try again.");
            }
            String branch = first(requestedBranch, string(config, "branch"), "main");
            if (requestedBranch == null || requestedBranch.isBlank()) {
                git(target, "checkout", branch);
                config = readConfig(target);
            }
            String name = first(string(config, "name"), requestedName);
            if (name.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "project.name is missing in radar-config.yaml");
            }
            String externalId = first(string(config, "id"), requestedId);
            if (externalId.isBlank()) {
                externalId = UUID.randomUUID().toString();
            }
            String radarPath = first(string(config, "radarPath"), requestedRadarPath, ".");
            Path radar = resolveRadar(target, radarPath);
            if (!Files.isDirectory(radar.resolve("tests/features"))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "radar project structure not found in " + radarPath
                                + ". Run `radar gitlab-init` in the project, commit it and try again.");
            }
            Path link = linkFor(externalId);
            createLink(link, radar);
            return new CheckoutResult(target, radar, link, safe(name), externalId, branch, radarPath,
                    first(string(config, "email"), email, ""), targetUrl);
        } catch (RuntimeException error) {
            deleteTree(target);
            throw error;
        } catch (IOException error) {
            deleteTree(target);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not check out Git project: " + error.getMessage(), error);
        }
    }

    @Async
    public void refreshAsync(String projectId) {
        refresh(projectId);
    }

    public void refresh(String projectId) {
        ProjectEntity project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
        ProjectIntegrationEntity integration = integrationRepository.findByProject_Id(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project integration not found"));
        ObjectNode parameters = parameters(integration);
        parameters.put("checkoutState", "CHECKING_OUT");
        parameters.remove("checkoutError");
        integrationRepository.save(integration);
        try {
            JsonNode repoNode = parameters.get("checkoutPath");
            if (repoNode == null || !repoNode.isTextual()) {
                throw new IllegalStateException("No checkout path is configured");
            }
            Path repo = Path.of(repoNode.asText());
            if (!Files.isDirectory(repo.resolve(".git"))) {
                throw new IllegalStateException("Checkout is missing: " + repo);
            }
            String branch = text(parameters.get("branch"), "main");
            String url = text(parameters.get("url"), "");
            String token = text(parameters.get("token"), "");
            git(repo, "fetch", "--quiet", authenticatedUrl(url, token), branch);
            git(repo, "reset", "--hard", "FETCH_HEAD");
            Map<String, Object> config = readConfig(repo);
            String configBranch = string(config, "branch");
            String configPath = string(config, "radarPath");
            if (configBranch != null && !configBranch.isBlank() && !configBranch.equals(branch)) {
                git(repo, "fetch", "--quiet", authenticatedUrl(url, token), configBranch);
                git(repo, "reset", "--hard", "FETCH_HEAD");
                parameters.put("branch", configBranch);
            }
            String radarPath = first(configPath, text(parameters.get("radarPath"), "."), ".");
            parameters.put("radarPath", radarPath);
            Path radar = resolveRadar(repo, radarPath);
            if (!Files.isDirectory(radar)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "radar project structure not found in " + radarPath
                                + ". Run `radar gitlab-init` and commit it.");
            }
            Path link = linkFor(project.getId());
            createLink(link, radar);
            parameters.put("path", link.toString());
            parameters.put("link", link.toString());
            parameters.put("checkoutState", "READY");
            parameters.put("lastCheckoutAt", Instant.now().toString());
            parameters.remove("checkoutError");
            integrationRepository.save(integration);
        } catch (Exception error) {
            parameters.put("checkoutState", "FAILED");
            parameters.put("checkoutError", clean(error.getMessage()));
            integrationRepository.save(integration);
            log.warn("Git checkout failed for project {}: {}", project.getName(), clean(error.getMessage()));
        }
    }

    public boolean webhookMatches(String projectId, String providedSecret) {
        ProjectIntegrationEntity integration = integrationRepository.findByProject_Id(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project integration not found"));
        String expected = text(parameters(integration).get("webhookSecret"), "");
        return !expected.isBlank() && providedSecret != null
                && java.security.MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                providedSecret.getBytes(StandardCharsets.UTF_8));
    }

    public void discard(CheckoutResult checkout) {
        if (checkout == null) return;
        try {
            if (checkout.link() != null && Files.isSymbolicLink(checkout.link())) {
                Files.deleteIfExists(checkout.link());
            }
            deleteTree(checkout.repository());
        } catch (IOException ignored) {
            // Best-effort cleanup.
        }
    }

    public ObjectNode parameters(ProjectIntegrationEntity integration) {
        JsonNode current = integration.getIntegrationParameters();
        if (current instanceof ObjectNode object) {
            return object;
        }
        ObjectNode object = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();
        integration.setIntegrationParameters(object);
        return object;
    }

    public Path checkoutsRoot() {
        return projectFiles.root().resolve(".checkouts");
    }

    private void createLink(Path link, Path radar) {
        try {
            Files.createDirectories(link.getParent());
            if (Files.isSymbolicLink(link)) {
                Files.delete(link);
            } else if (Files.exists(link)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Project folder already exists");
            }
            Files.createSymbolicLink(link, radar.toAbsolutePath().normalize());
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not create project symlink: " + error.getMessage(), error);
        }
    }

    private Path linkFor(String name) {
        return projectFiles.root().resolve(safe(name));
    }

    private Path resolveRadar(Path repo, String radarPath) {
        Path root = repo.toAbsolutePath().normalize();
        Path radar = root.resolve(radarPath == null || radarPath.isBlank() ? "." : radarPath).normalize();
        if (!radar.startsWith(root)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "radarPath escapes the repository");
        }
        return radar;
    }

    private Map<String, Object> readConfig(Path repo) {
        Path file = Files.isRegularFile(repo.resolve("radar-config.yaml"))
                ? repo.resolve("radar-config.yaml")
                : repo.resolve("radar-condig.yaml");
        if (!Files.isRegularFile(file)) {
            return Map.of();
        }
        try {
            Object loaded = new Yaml().load(Files.readString(file));
            if (!(loaded instanceof Map<?, ?> root)) {
                return Map.of();
            }
            Object project = root.get("project");
            Map<?, ?> values = project instanceof Map<?, ?> nested ? nested : root;
            java.util.Map<String, Object> result = new java.util.HashMap<>();
            values.forEach((key, value) -> result.put(String.valueOf(key), value));
            return result;
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read radar-config.yaml", error);
        }
    }

    private String containerUrl(String url) {
        URI uri = URI.create(url);
        String host = uri.getHost();
        if (host == null || uri.getScheme() == null
                || !(uri.getScheme().equalsIgnoreCase("http") || uri.getScheme().equalsIgnoreCase("https"))) {
            return url;
        }
        if (!host.equalsIgnoreCase("localhost") && !host.equals("127.0.0.1") && !host.equals("::1") && !host.equals("[::1]")) {
            return url;
        }
        try {
            return new URI(uri.getScheme(), uri.getUserInfo(), "host.docker.internal", uri.getPort(),
                    uri.getPath(), uri.getQuery(), uri.getFragment()).toString();
        } catch (Exception error) {
            throw new IllegalArgumentException("Invalid Git URL", error);
        }
    }

    private String authenticatedUrl(String url, String token) {
        if (url == null || url.isBlank() || token == null || token.isBlank()) return url;
        URI uri = URI.create(url);
        String userInfo = "oauth2:" + URLEncoder.encode(token, StandardCharsets.UTF_8).replace("+", "%20");
        try {
            return new URI(uri.getScheme(), userInfo, uri.getHost(), uri.getPort(),
                    uri.getPath(), uri.getQuery(), uri.getFragment()).toString();
        } catch (Exception error) {
            throw new IllegalArgumentException("Invalid Git URL", error);
        }
    }

    private String git(Path directory, String... args) {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.addAll(List.of(args));
        ProcessBuilder builder = new ProcessBuilder(command);
        if (directory != null) builder.directory(directory.toFile());
        builder.redirectErrorStream(true);
        builder.environment().put("GIT_TERMINAL_PROMPT", "0");
        try {
            Process process = builder.start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!process.waitFor(GIT_TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException("git command timed out");
            }
            if (process.exitValue() != 0) {
                throw new IllegalStateException(clean(output));
            }
            return output.trim();
        } catch (IOException error) {
            throw new IllegalStateException("git command failed: " + error.getMessage(), error);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("git command interrupted", error);
        }
    }

    private String first(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return value;
        }
        return "";
    }

    private String string(Map<String, Object> values, String key) {
        Object value = values.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private String text(JsonNode node, String fallback) {
        return node == null || !node.isTextual() ? fallback : node.asText();
    }

    private String json(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String clean(String value) {
        return value == null ? "Unknown error" : value.replaceAll("\\s+", " ").trim();
    }

    private String safe(String value) {
        String result = value == null ? "project" : value.replaceAll("[^A-Za-z0-9._-]+", "-");
        return result.isBlank() ? "project" : result;
    }

    private void deleteTree(Path root) {
        if (root == null || !Files.exists(root)) return;
        try (var stream = Files.walk(root)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                try { Files.deleteIfExists(path); } catch (IOException ignored) { }
            });
        } catch (IOException ignored) { }
    }
}
