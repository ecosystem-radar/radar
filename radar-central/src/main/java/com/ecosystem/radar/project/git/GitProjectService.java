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

import com.ecosystem.radar.project.config.ProjectsProperties;
import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.repository.ProjectRepository;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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

@Service
@RequiredArgsConstructor
public class GitProjectService {

    private static final Logger log = LoggerFactory.getLogger(GitProjectService.class);
    private static final Duration GIT_TIMEOUT = Duration.ofMinutes(3);
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();

    private final ProjectsProperties properties;
    private final ProjectRepository projectRepository;
    private final ProjectIntegrationRepository integrationRepository;

    public record CheckoutResult(Path repository, Path radar, Path link, String name, String externalId,
                                 String branch, String radarPath, String email) {
    }

    public CheckoutResult checkoutNew(String requestedName, String requestedId, String email, String url,
                                      String token, String requestedBranch, String requestedRadarPath) {
        if (url == null || url.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Git repository URL is required");
        }
        String safeName = safe(requestedName);
        Path checkouts = checkoutsRoot();
        Path target = checkouts.resolve(safeName + "-" + UUID.randomUUID().toString().substring(0, 8));
        try {
            Files.createDirectories(checkouts);
            git(null, "clone", "--quiet", authenticatedUrl(url, token), target.toString());
            git(target, "remote", "set-url", "origin", url);
            String branch = first(requestedBranch, "main");
            git(target, "checkout", branch);
            Map<String, Object> config = readConfig(target);
            String name = first(string(config, "name"), requestedName);
            String externalId = first(string(config, "id"), requestedId);
            if (externalId == null || externalId.isBlank()) {
                externalId = UUID.randomUUID().toString();
            }
            branch = first(string(config, "branch"), branch);
            String radarPath = first(string(config, "radarPath"), requestedRadarPath, ".");
            Path radar = resolveRadar(target, radarPath);
            boolean hasConfig = Files.isRegularFile(target.resolve("radar-config.yaml"))
                    || Files.isRegularFile(target.resolve("radar-condig.yaml"));
            if (!Files.isDirectory(radar.resolve("tests/features"))) {
                scaffold(target, radarPath, name, externalId, email, branch, hasConfig);
            } else if (!hasConfig) {
                writeDefaultConfig(target, name, externalId, email, branch, radarPath);
            }
            Path link = linkFor(name);
            createLink(link, radar);
            return new CheckoutResult(target, radar, link, safe(name), externalId, branch, radarPath,
                    first(string(config, "email"), email, ""));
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
    public void refreshAsync(UUID projectId) {
        refresh(projectId);
    }

    public void refresh(UUID projectId) {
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
                scaffold(repo, radarPath, project.getName(), text(parameters.get("id"), ""),
                        text(parameters.get("email"), ""), text(parameters.get("branch"), "main"));
            }
            Path link = linkFor(project.getName());
            createLink(link, radar);
            parameters.put("path", radar.toString());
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

    public String applyDraftAndCreateMergeRequest(UUID projectId, UUID draftId, Path draft,
                                                   Path radar, String draftName) {
        ProjectEntity project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
        ProjectIntegrationEntity integration = integrationRepository.findByProject_Id(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project integration not found"));
        ObjectNode parameters = parameters(integration);
        String repoPath = text(parameters.get("checkoutPath"), "");
        String url = text(parameters.get("url"), "");
        String token = text(parameters.get("token"), "");
        String target = text(parameters.get("branch"), "main");
        if (repoPath.isBlank() || url.isBlank() || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Git URL and token are required to create a merge request");
        }
        Path repo = Path.of(repoPath);
        if (!Files.isDirectory(repo.resolve(".git"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Git checkout is missing");
        }
        if (!Files.isDirectory(draft)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Draft folder does not exist");
        }
        String source = "radar/draft-" + draftId.toString().substring(0, 8);
        String authUrl = authenticatedUrl(url, token);
        boolean pushed = false;
        try {
            if (!git(repo, "status", "--porcelain", "--untracked-files=no").isBlank()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Checkout has local changes");
            }
            git(repo, "fetch", "--quiet", authUrl, target);
            git(repo, "checkout", "-B", source, "FETCH_HEAD");
            replaceDraft(draft, radar, repo);
            git(repo, "add", "-A");
            if (git(repo, "status", "--porcelain").isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Draft has no changes to create a merge request");
            }
            String email = text(parameters.get("email"), "radar@localhost");
            git(repo, "-c", "user.name=radar", "-c", "user.email=" + email,
                    "commit", "-m", "Apply radar draft: " + draftName);
            git(repo, "push", "--quiet", authUrl, "HEAD:" + source);
            pushed = true;
            String mergeRequest = createGitLabMergeRequest(url, token, source, target, draftName);
            // The MR exists now; switching back is best effort and must not roll it back.
            try {
                git(repo, "checkout", "-f", "-B", target, "FETCH_HEAD");
                git(repo, "branch", "-D", source);
            } catch (Exception ignored) {
                // Leave the checkout on the draft branch if target cannot be restored.
            }
            return mergeRequest;
        } catch (ResponseStatusException error) {
            restoreCheckout(repo, authUrl, target, source, pushed);
            throw error;
        } catch (Exception error) {
            restoreCheckout(repo, authUrl, target, source, pushed);
            if (pushed) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Merge request failed; remote draft branch was removed: " + clean(error.getMessage()), error);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not create merge request: " + clean(error.getMessage()), error);
        } finally {
            if (pushed) {
                try { git(repo, "branch", "-D", source); } catch (Exception ignored) { }
            }
        }
    }

    private void restoreCheckout(Path repo, String authUrl, String target, String source, boolean pushed) {
        try {
            git(repo, "checkout", "-f", "-B", target, "FETCH_HEAD");
            git(repo, "branch", "-D", source);
        } catch (Exception ignored) {
            // Keep the original failure; the checkout is managed and can be refreshed.
        }
        if (pushed) {
            try {
                git(repo, "push", "--quiet", authUrl, "--delete", source);
            } catch (Exception ignored) {
                // Best effort; a stale remote branch can be removed on retry.
            }
        }
    }

    private void replaceDraft(Path draft, Path radar, Path repo) throws IOException {
        if (!Files.isDirectory(radar)) Files.createDirectories(radar);
        java.util.Set<Path> desired = new java.util.HashSet<>();
        try (var stream = Files.walk(draft)) {
            stream.forEach(path -> {
                Path relative = draft.relativize(path);
                if (!relative.toString().isEmpty()) desired.add(relative);
            });
        }
        try (var stream = Files.walk(radar)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                Path relative = radar.relativize(path);
                if (relative.toString().isEmpty() || skipped(relative) || desired.contains(relative)) return;
                try { Files.deleteIfExists(path); } catch (IOException ignored) { }
            });
        }
        try (var stream = Files.walk(draft)) {
            for (Path path : stream.toList()) {
                Path relative = draft.relativize(path);
                if (relative.toString().isEmpty() || skipped(relative)) continue;
                Path destination = radar.resolve(relative).normalize();
                if (Files.isDirectory(path)) {
                    Files.createDirectories(destination);
                } else if (Files.isRegularFile(path) && !Files.isSymbolicLink(path)) {
                    Files.createDirectories(destination.getParent());
                    Files.copy(path, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                            java.nio.file.StandardCopyOption.COPY_ATTRIBUTES);
                }
            }
        }
    }

    private boolean skipped(Path relative) {
        for (Path part : relative) {
            if (part.toString().equals(".git")) return true;
        }
        return false;
    }

    public boolean webhookMatches(UUID projectId, String providedSecret) {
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
        return Path.of(properties.getDirectory()).toAbsolutePath().normalize().resolve(".checkouts");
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
        return Path.of(properties.getDirectory()).toAbsolutePath().normalize().resolve(safe(name));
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

    private void copyTemplate(Path radar) throws IOException {
        for (String relative : List.of(
                "README.md",
                "ecosystems/example/example.json",
                "ecosystems/example/resources/http/hello.json",
                "tests/features/example/hello.rfreature",
                "tests/plans/example/example.yaml",
                "tests/resources/example/http/hello-parameters.json")) {
            Path destination = radar.resolve(relative);
            if (Files.exists(destination)) continue;
            try (var stream = GitProjectService.class.getResourceAsStream("/project-init/" + relative)) {
                if (stream == null) continue;
                Files.createDirectories(destination.getParent());
                Files.copy(stream, destination);
            }
        }
    }

    private void writeDefaultConfig(Path repo, String name, String externalId, String email,
                                    String branch, String radarPath) throws IOException {
        String content = "project:\n"
                + "  name: " + name + "\n"
                + "  id: " + externalId + "\n"
                + "  integration: git\n"
                + "  email: " + (email == null ? "" : email) + "\n"
                + "  branch: " + branch + "\n"
                + "  radarPath: " + radarPath + "\n";
        Files.writeString(repo.resolve("radar-config.yaml"), content, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    private void scaffold(Path repo, String radarPath, String name, String externalId,
                          String email, String branch) throws IOException {
        scaffold(repo, radarPath, name, externalId, email, branch, false);
    }

    private void scaffold(Path repo, String radarPath, String name, String externalId,
                          String email, String branch, boolean hasConfig) throws IOException {
        Path radar = resolveRadar(repo, radarPath);
        Files.createDirectories(radar.resolve("ecosystems"));
        Files.createDirectories(radar.resolve("tests/features"));
        Files.createDirectories(radar.resolve("tests/plans"));
        Files.createDirectories(radar.resolve("tests/resources"));
        copyTemplate(radar);
        if (!hasConfig) {
            writeDefaultConfig(repo, name, externalId, email, branch, radarPath);
        }
    }

    private String createGitLabMergeRequest(String repositoryUrl, String token, String source,
                                            String target, String title) throws IOException, InterruptedException {
        URI uri = URI.create(repositoryUrl);
        String path = uri.getPath() == null ? "" : uri.getPath();
        if (path.endsWith(".git")) path = path.substring(0, path.length() - 4);
        path = path.replaceFirst("^/+", "");
        if (path.isBlank()) throw new IllegalArgumentException("Git repository URL has no project path");
        String base = uri.getScheme() + "://" + uri.getHost()
                + (uri.getPort() < 0 ? "" : ":" + uri.getPort());
        String api = base + "/api/v4/projects/" + URLEncoder.encode(path, StandardCharsets.UTF_8)
                + "/merge_requests";
        String body = "{\"source_branch\":\"" + json(source) + "\",\"target_branch\":\"" + json(target)
                + "\",\"title\":\"" + json("Apply radar draft: " + title) + "\",\"remove_source_branch\":false}";
        HttpRequest request = HttpRequest.newBuilder(URI.create(api))
                .timeout(Duration.ofSeconds(30))
                .header("PRIVATE-TOKEN", token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("GitLab returned HTTP " + response.statusCode());
        }
        JsonNode json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(response.body());
        if (json.hasNonNull("web_url")) return json.get("web_url").asText();
        return base + "/" + path + "/-/merge_requests";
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
