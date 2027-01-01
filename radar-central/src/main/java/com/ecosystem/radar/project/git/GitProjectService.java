/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.project.git;

import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystems.radar.project.ProjectRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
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
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.yaml.snakeyaml.Yaml;

/** Owns Git repositories and branch worktrees; radar never stores a checkout path in Git metadata. */
@Service
@RequiredArgsConstructor
public class GitProjectService {

    private static final Logger log = LoggerFactory.getLogger(GitProjectService.class);
    private static final Duration GIT_TIMEOUT = Duration.ofMinutes(3);
    private static final List<String> TEMPLATE_FILES = List.of(
            "README.md",
            "radar/ecosystems/definitions/.gitkeep",
            "radar/ecosystems/resources/.gitkeep",
            "radar/tests/features/.gitkeep",
            "radar/tests/plans/.gitkeep",
            "radar/tests/resources/.gitkeep");

    private final ProjectRepository projectFiles;
    private final ProjectIntegrationRepository integrationRepository;
    private final ProjectBranchRepository branches;
    private final org.springframework.core.io.ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;

    @Value("${radar.git-author-name:radar}")
    private String gitAuthorName;

    @Value("${radar.git-author-email:radar@localhost}")
    private String gitAuthorEmail;

    public record GitLabImport(@NonNull String name, @NonNull String externalId, @NonNull String branch, @NonNull List<String> branches) {
    }

    /** Creates the main worktree as a normal local Git repository. */
    public void initializeLocal(@NonNull String projectId, @NonNull String baseBranchId, @NonNull String branchName, @NonNull String projectName,
                                boolean copyTemplate) {
        Path project = projectDirectory(projectId);
        Path repo = project.resolve(baseBranchId.toString());
        try {
            Files.createDirectories(repo);
            if (copyTemplate) copyTemplate(repo, projectName);
            if (!Files.isDirectory(repo.resolve(".git"))) {
                git(repo, "init", "-b", branchName);
                git(repo, "config", "user.name", gitAuthorName);
                git(repo, "config", "user.email", gitAuthorEmail);
            }
            commitAll(repo, "Initialize " + projectName);
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not initialize project repository: " + error.getMessage(), error);
        }
    }

    /** Clones a GitLab repository into the main worktree and returns its branch inventory. */
    public GitLabImport cloneGitLab(@NonNull String projectId, @NonNull String baseBranchId, @Nullable String requestedBranch,
                                    @NonNull String url, @Nullable String token) {
        if (url.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Git repository URL is required");
        }
        Path project = projectDirectory(projectId);
        Path repo = project.resolve(baseBranchId.toString());
        String targetUrl = containerUrl(url);
        try {
            Files.createDirectories(project);
            git(null, "clone", "--quiet", authenticatedUrl(targetUrl, token), repo.toString());
            if (requestedBranch != null && !requestedBranch.isBlank()) {
                git(repo, "checkout", requestedBranch);
            }
            git(repo, "remote", "set-url", "origin", targetUrl);
            Map<String, Object> config = readConfig(repo);
            String branch = first(requestedBranch, currentBranch(repo));
            if (branch == null || branch.isBlank()) branch = "main";
            if (!branch.equals(currentBranch(repo))) {
                git(repo, "checkout", branch);
                config = readConfig(repo);
            }
            String name = first(string(config, "name"), "");
            if (name.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "project.name is missing in radar-config.yaml");
            }
            if (!Files.isDirectory(repo.resolve("radar/tests/features"))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "radar project structure not found under radar/tests/features. "
                                + "Run `radar gitlab-init` in the project, commit it and try again.");
            }
            String externalId = first(string(config, "id"), projectId);
            String branchList = git(repo, "for-each-ref", "--format=%(refname:short)", "refs/remotes/origin/");
            List<String> branches = new ArrayList<>();
            for (String line : branchList.split("\\R")) {
                String value = line.trim();
                if (value.isBlank() || value.equals("origin") || value.endsWith("/HEAD")) continue;
                if (value.startsWith("origin/")) value = value.substring("origin/".length());
                if (!value.isBlank() && !branches.contains(value)) branches.add(value);
            }
            if (!branches.contains(branch)) branches.add(0, branch);
            return new GitLabImport(name, externalId, branch, branches.stream().sorted().toList());
        } catch (RuntimeException error) {
            deleteTree(repo);
            if (error instanceof ResponseStatusException) throw error;
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not check out Git project: " + error.getMessage(), error);
        } catch (IOException error) {
            deleteTree(repo);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not check out Git project: " + error.getMessage(), error);
        }
    }

    public void createWorktree(@NonNull String projectId, @NonNull String baseBranchId, @NonNull String branchId, @NonNull String branchName,
                               boolean fromRemote) {
        Path main = baseRepo(projectId, baseBranchId);
        Path target = projectFiles.projectDirectory(projectId).resolve(branchId.toString());
        if (Files.isDirectory(target)) return;
        try {
            if (fromRemote) {
                git(main, "worktree", "add", "--quiet", target.toString(), "-b", branchName,
                        "origin/" + branchName);
            } else {
                git(main, "worktree", "add", "--quiet", target.toString(), "-b", branchName);
            }
        } catch (RuntimeException error) {
            deleteTree(target);
            throw error;
        }
    }

    public void createCommitWorktree(@NonNull String projectId, @NonNull String baseBranchId, @NonNull String branchId,
                                     @NonNull String branchName, @NonNull String commitId) {
        Path main = baseRepo(projectId, baseBranchId);
        Path target = projectFiles.projectDirectory(projectId).resolve(branchId.toString());
        if (Files.isDirectory(target)) return;
        try {
            git(main, "worktree", "add", "--quiet", target.toString(), "-b", branchName, commitId);
        } catch (RuntimeException error) {
            deleteTree(target);
            throw error;
        }
    }

    /** Reads the subject line of a commit for display in branch listings. */
    public @Nullable String commitMessage(@NonNull String projectId, @NonNull String baseBranchId,
                                          @Nullable String commitId) {
        if (commitId == null || commitId.isBlank()) return null;
        try {
            return git(baseRepo(projectId, baseBranchId), "show", "-s", "--format=%s", commitId);
        } catch (RuntimeException error) {
            log.warn("Could not read commit message for {}: {}", commitId, error.getMessage());
            return null;
        }
    }

    public String resolveCommit(@NonNull String projectId, @NonNull String baseBranchId, @NonNull String sourceBranch,
                                @NonNull String commitId) {
        if (!commitId.matches("[0-9a-fA-F]{7,64}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid commit id");
        }
        Path main = baseRepo(projectId, baseBranchId);
        String sourceRef = "origin/" + sourceBranch;
        try {
            git(main, "rev-parse", "--verify", sourceRef);
        } catch (RuntimeException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Source branch not found: " + sourceBranch, error);
        }
        String full;
        try {
            full = git(main, "rev-parse", "--verify", commitId + "^{commit}");
        } catch (RuntimeException error) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Commit not found: " + commitId, error);
        }
        try {
            git(main, "merge-base", "--is-ancestor", full, sourceRef);
        } catch (RuntimeException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Commit " + full + " is not part of branch " + sourceBranch, error);
        }
        return full;
    }

    public String gitlabBaseUrl(@Nullable String url) {
        if (url == null || url.isBlank()) return "";
        try {
            URI uri = URI.create(containerUrl(url));
            if (uri.getScheme() == null || uri.getHost() == null) return "";
            return uri.getScheme() + "://" + uri.getHost() + (uri.getPort() == -1 ? "" : ":" + uri.getPort());
        } catch (IllegalArgumentException error) {
            return "";
        }
    }

    public @Nullable String mergeRequestUrl(@NonNull String projectId, @Nullable String relative) {
        if (relative == null || relative.isBlank()) return null;
        ProjectIntegrationEntity integration = integrationRepository.findByProject_Id(projectId).orElse(null);
        if (integration == null) return null;
        String base = text(parameters(integration).get("baseUrl"), "");
        if (base.isBlank()) base = gitlabBaseUrl(text(parameters(integration).get("url"), ""));
        if (base.isBlank()) return null;
        return base.replaceAll("/+$", "") + (relative.startsWith("/") ? relative : "/" + relative);
    }

    public @Nullable String pipelineUrl(@NonNull String projectId, @Nullable String commitId,
                                        @Nullable String mergeRequestUrl) {
        if (commitId == null || commitId.isBlank()) return null;
        if (mergeRequestUrl != null && !mergeRequestUrl.isBlank()) {
            return mergeRequestUrl.replaceAll("/+$", "") + "/pipelines";
        }
        ProjectIntegrationEntity integration = integrationRepository.findByProject_Id(projectId).orElse(null);
        if (integration == null) return null;
        ObjectNode parameters = parameters(integration);
        String base = text(parameters.get("baseUrl"), "");
        if (base.isBlank()) base = gitlabBaseUrl(text(parameters.get("url"), ""));
        String path = gitlabProjectPath(text(parameters.get("url"), ""));
        if (base.isBlank() || path.isBlank()) return null;
        return base.replaceAll("/+$", "") + "/" + path + "/-/commit/"
                + commitId + "/pipelines";
    }

    public @Nullable String resolveMergeRequestPath(@NonNull String projectId, @NonNull String commitId) {
        ProjectIntegrationEntity integration = integrationRepository.findByProject_Id(projectId).orElse(null);
        if (integration == null || !"gitlab".equals(integration.getType())) return null;
        ObjectNode parameters = parameters(integration);
        String url = text(parameters.get("url"), "");
        String token = text(parameters.get("token"), "");
        if (url.isBlank() || token.isBlank()) return null;
        String base = text(parameters.get("baseUrl"), "");
        if (base.isBlank()) base = gitlabBaseUrl(url);
        if (base.isBlank()) return null;
        String repositoryPath = gitlabProjectPath(url);
        if (repositoryPath.isBlank()) return null;
        String project = URLEncoder.encode(repositoryPath, StandardCharsets.UTF_8).replace("+", "%20");
        String target = base.replaceAll("/+$", "") + "/api/v4/projects/" + project
                + "/repository/commits/" + URLEncoder.encode(commitId, StandardCharsets.UTF_8)
                + "/merge_requests";
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(target))
                    .timeout(Duration.ofSeconds(30))
                    .header("PRIVATE-TOKEN", token)
                    .GET()
                    .build();
            HttpResponse<String> response = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10)).build()
                    .send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("GitLab merge request lookup failed for commit {}: HTTP {}", commitId, response.statusCode());
                return null;
            }
            JsonNode found = objectMapper.readTree(response.body());
            if (!found.isArray()) return null;
            Integer selected = null;
            boolean merged = false;
            for (JsonNode item : found) {
                String state = item.path("state").asText("");
                boolean isMerged = "merged".equals(state);
                if (item.hasNonNull("iid") && (selected == null || (isMerged && !merged))) {
                    selected = item.get("iid").asInt();
                    merged = isMerged;
                }
            }
            if (selected == null) return null;
            return "/" + repositoryPath + "/-/merge_requests/" + selected;
        } catch (IOException | InterruptedException error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            log.warn("GitLab merge request lookup failed for commit {}: {}", commitId, error.getMessage());
            return null;
        }
    }

    private String gitlabProjectPath(@NonNull String url) {
        try {
            URI uri = URI.create(containerUrl(url));
            String path = uri.getPath() == null ? "" : uri.getPath().replaceAll("^/+", "").replaceAll("/+$", "");
            if (path.endsWith(".git")) path = path.substring(0, path.length() - 4);
            return path;
        } catch (IllegalArgumentException error) {
            return "";
        }
    }

    public Path repositoryPath(@NonNull String projectId, @NonNull String branchId) {
        return projectFiles.projectDirectory(projectId).resolve(branchId.toString());
    }

    public void validateBranchName(@NonNull String name) {
        try {
            git(null, "check-ref-format", "--branch", name);
        } catch (RuntimeException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Invalid branch name: " + name, error);
        }
    }

    public void deleteWorktree(@NonNull String projectId, @NonNull String baseBranchId, @NonNull String branchId, @NonNull String branchName,
                               boolean deleteGitBranch) {
        Path main = baseRepo(projectId, baseBranchId);
        Path target = projectFiles.projectDirectory(projectId).resolve(branchId.toString());
        try {
            if (Files.exists(target)) {
                try {
                    git(main, "worktree", "remove", "--force", target.toString());
                } catch (RuntimeException error) {
                    log.warn("git worktree remove failed for {}: {}", target, error.getMessage());
                    deleteTree(target);
                    try { git(main, "worktree", "prune"); } catch (RuntimeException ignored) { }
                }
            }
            if (deleteGitBranch) {
                try { git(main, "branch", "-D", branchName); } catch (RuntimeException ignored) { }
            }
        } catch (RuntimeException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not remove branch worktree: " + error.getMessage(), error);
        }
    }

    public void commitBranch(@NonNull String projectId, @NonNull String branchId, @NonNull String message) {
        Path worktree = projectFiles.projectDirectory(projectId).resolve(branchId.toString());
        commitAll(worktree, message);
    }

    public void deleteRemoteBranch(@NonNull String projectId, @NonNull String branchId, @NonNull String branchName, @NonNull String url, @NonNull String token) {
        Path worktree = projectFiles.projectDirectory(projectId).resolve(branchId.toString());
        git(worktree, "push", "--quiet", authenticatedUrl(url, token), ":refs/heads/" + branchName);
    }

    public void pushBranch(@NonNull String projectId, @NonNull String branchId, @NonNull String branchName, @NonNull String url, @NonNull String token) {
        Path worktree = projectFiles.projectDirectory(projectId).resolve(branchId.toString());
        git(worktree, "push", "--quiet", authenticatedUrl(url, token), "HEAD:refs/heads/" + branchName);
    }

    public void pullBranch(@NonNull String projectId, @NonNull String branchId, @NonNull String branchName, @NonNull String url, @NonNull String token) {
        Path worktree = projectFiles.projectDirectory(projectId).resolve(branchId.toString());
        git(worktree, "fetch", "--quiet", authenticatedUrl(url, token), "refs/heads/" + branchName);
        try {
            git(worktree, "-c", "user.name=" + gitAuthorName, "-c", "user.email=" + gitAuthorEmail,
                    "merge", "--no-edit", "FETCH_HEAD");
        } catch (RuntimeException error) {
            try { git(worktree, "merge", "--abort"); } catch (RuntimeException ignored) { }
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Could not pull " + branchName + ": " + error.getMessage(), error);
        }
    }

    public void mergeIntoMain(@NonNull String projectId, @NonNull String baseBranchId, @NonNull String branchName, @NonNull String message) {
        Path main = baseRepo(projectId, baseBranchId);
        try {
            git(main, "-c", "user.name=" + gitAuthorName, "-c", "user.email=" + gitAuthorEmail,
                    "merge", "--no-ff", branchName, "-m", message);
        } catch (RuntimeException error) {
            try { git(main, "merge", "--abort"); } catch (RuntimeException ignored) { }
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Could not merge " + branchName + " into main: " + error.getMessage(), error);
        }
    }

    public void createMergeRequest(@NonNull String projectId, @NonNull String sourceBranch,
                                   @NonNull String targetBranch, boolean autoMerge) {
        ProjectIntegrationEntity integration = integrationRepository.findByProject_Id(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project integration not found"));
        if (!"gitlab".equals(integration.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Merge requests require a GitLab project");
        }
        ObjectNode parameters = parameters(integration);
        String url = text(parameters.get("url"), "");
        String token = text(parameters.get("token"), "");
        if (url.isBlank() || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "GitLab repository URL and access token are required for merge requests");
        }
        URI repository;
        try {
            repository = URI.create(containerUrl(url));
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid GitLab repository URL", error);
        }
        String path = repository.getPath() == null ? "" : repository.getPath().replaceAll("^/+", "").replaceAll("/+$", "");
        if (path.endsWith(".git")) path = path.substring(0, path.length() - 4);
        if (path.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "GitLab repository URL has no project path");
        }
        String base = repository.getScheme() + "://" + repository.getHost()
                + (repository.getPort() == -1 ? "" : ":" + repository.getPort());
        String project = URLEncoder.encode(path, StandardCharsets.UTF_8).replace("+", "%20");
        String title = "Merge branch '" + sourceBranch + "' into '" + targetBranch + "'";
        String body = "source_branch=" + encodeForm(sourceBranch)
                + "&target_branch=" + encodeForm(targetBranch)
                + "&title=" + encodeForm(title);
        String mergeRequestPath = "/api/v4/projects/" + project + "/merge_requests";
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10)).build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(base + mergeRequestPath))
                    .timeout(Duration.ofSeconds(30))
                    .header("PRIVATE-TOKEN", token)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "GitLab merge request failed (" + response.statusCode() + "): " + response.body());
            }
            if (!autoMerge) return;
            int iid = objectMapper.readTree(response.body()).path("iid").asInt(-1);
            if (iid <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "GitLab did not return a merge request id for auto-merge");
            }
            HttpRequest autoMergeRequest = HttpRequest.newBuilder(
                            URI.create(base + mergeRequestPath + "/" + iid + "/merge"))
                    .timeout(Duration.ofSeconds(30))
                    .header("PRIVATE-TOKEN", token)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .PUT(HttpRequest.BodyPublishers.ofString("auto_merge=true"))
                    .build();
            HttpResponse<String> autoMergeResponse = client.send(autoMergeRequest, HttpResponse.BodyHandlers.ofString());
            if (autoMergeResponse.statusCode() < 200 || autoMergeResponse.statusCode() >= 300) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "GitLab auto-merge failed (" + autoMergeResponse.statusCode() + "): "
                                + autoMergeResponse.body());
            }
        } catch (java.io.IOException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not reach GitLab: " + error.getMessage(), error);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GitLab request interrupted", error);
        }
    }

    private static String encodeForm(@NonNull String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public void fetchRemote(@NonNull String projectId, @NonNull String baseBranchId, @NonNull String url, @NonNull String token) {
        Path main = baseRepo(projectId, baseBranchId);
        git(main, "fetch", "--quiet", "--prune", authenticatedUrl(url, token),
                "+refs/heads/*:refs/remotes/origin/*");
    }

    public List<String> remoteBranches(@NonNull String projectId, @NonNull String baseBranchId) {
        Path main = baseRepo(projectId, baseBranchId);
        String output = git(main, "for-each-ref", "--format=%(refname:short)", "refs/remotes/origin/");
        List<String> result = new ArrayList<>();
        for (String line : output.split("\\R")) {
            String value = line.trim();
            if (value.isBlank() || value.equals("origin") || value.endsWith("/HEAD")) continue;
            if (value.startsWith("origin/")) value = value.substring("origin/".length());
            if (!value.isBlank() && !result.contains(value)) result.add(value);
        }
        return result.stream().sorted().toList();
    }

    public ObjectNode parameters(@NonNull ProjectIntegrationEntity integration) {
        JsonNode current = integration.getIntegrationParameters();
        if (current instanceof ObjectNode object) return object;
        ObjectNode object = JsonNodeFactory.instance.objectNode();
        integration.setIntegrationParameters(object);
        return object;
    }

    public boolean webhookMatches(@NonNull String projectId, @Nullable String providedSecret) {
        ProjectIntegrationEntity integration = integrationRepository.findByProject_Id(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project integration not found"));
        String expected = text(parameters(integration).get("webhookSecret"), "");
        return !expected.isBlank() && providedSecret != null
                && java.security.MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                providedSecret.getBytes(StandardCharsets.UTF_8));
    }

    @Async
    public void refreshAsync(@NonNull String projectId) {
        try {
            refreshMainBranches(projectId);
        } catch (RuntimeException error) {
            log.warn("Git refresh failed for project {}: {}", projectId, error.getMessage());
            integrationRepository.findByProject_Id(projectId).ifPresent(integration -> {
                ObjectNode parameters = parameters(integration);
                parameters.put("checkoutState", "FAILED");
                parameters.put("checkoutError", error.getMessage());
                integrationRepository.save(integration);
            });
        }
    }

    /** Synchronously fetches remote heads and resets every Radar main branch worktree. */
    public void refreshMainBranches(@NonNull String projectId) {
        ProjectIntegrationEntity integration = integrationRepository.findByProject_Id(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project integration not found"));
        ObjectNode parameters = parameters(integration);
        if (!"gitlab".equals(integration.getType())) return;
        ProjectBranchEntity base = branches
                .findFirstByProject_IdAndKindOrderByCreatedAtAsc(projectId, com.ecosystem.radar.projectbranch.model.ProjectBranchKind.MAIN)
                .orElse(null);
        if (base == null) return;
        String url = text(parameters.get("url"), "");
        String token = text(parameters.get("token"), "");
        fetchRemote(projectId, base.getId(), url, token);
        List<ProjectBranchEntity> mains = branches.findByProject_IdOrderByCreatedAtAsc(projectId).stream()
                .filter(ProjectBranchEntity::isMain).toList();
        for (ProjectBranchEntity main : mains) {
            Path worktree = projectFiles.projectDirectory(projectId).resolve(main.getId().toString());
            git(worktree, "reset", "--hard", "origin/" + main.getName());
        }
        parameters.put("checkoutState", "READY");
        parameters.put("lastCheckoutAt", java.time.Instant.now().toString());
        parameters.remove("checkoutError");
        integrationRepository.save(integration);
    }

    public String currentBranch(@NonNull String projectId, @NonNull String branchId) {
        return currentBranch(projectFiles.projectDirectory(projectId).resolve(branchId.toString()));
    }

    private void commitAll(Path repo, String message) {
        try {
            if (!Files.exists(repo.resolve(".git"))) return;
            git(repo, "add", "-A");
            if (hasStagedChanges(repo)) {
                git(repo, "-c", "user.name=" + gitAuthorName, "-c", "user.email=" + gitAuthorEmail,
                        "commit", "--quiet", "-m", message);
            }
        } catch (RuntimeException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not commit project changes: " + error.getMessage(), error);
        }
    }

    private boolean hasStagedChanges(Path repo) {
        try {
            ProcessBuilder builder = new ProcessBuilder("git", "diff", "--cached", "--quiet");
            builder.directory(repo.toFile());
            builder.redirectErrorStream(true);
            Process process = builder.start();
            process.getInputStream().readAllBytes();
            if (!process.waitFor(GIT_TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException("git command timed out");
            }
            return process.exitValue() != 0;
        } catch (IOException error) {
            throw new IllegalStateException("git command failed: " + error.getMessage(), error);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("git command interrupted", error);
        }
    }

    private String currentBranch(Path repo) {
        try {
            return git(repo, "symbolic-ref", "--short", "HEAD");
        } catch (RuntimeException error) {
            return null;
        }
    }

    private Path projectDirectory(String projectId) {
        return projectFiles.root().resolve(projectId).normalize();
    }

    private Path baseRepo(String projectId, String baseBranchId) {
        return projectFiles.projectDirectory(projectId).resolve(baseBranchId.toString());
    }

    private void copyTemplate(Path repo, String projectName) throws IOException {
        for (String file : TEMPLATE_FILES) {
            Path destination = repo.resolve(file).normalize();
            if (!destination.startsWith(repo)) continue;
            org.springframework.core.io.Resource resource = resourceLoader.getResource("classpath:project-init/" + file);
            if (!resource.exists()) continue;
            Files.createDirectories(destination.getParent());
            try (var input = resource.getInputStream()) {
                if ("README.md".equals(file)) {
                    String content = new String(input.readAllBytes(), StandardCharsets.UTF_8)
                            .replace("__PROJECT_NAME__", projectName);
                    Files.writeString(destination, content, StandardCharsets.UTF_8);
                } else {
                    Files.copy(input, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private Map<String, Object> readConfig(Path repo) {
        Path file = repo.resolve("radar-config.yaml");
        if (!Files.isRegularFile(file)) file = repo.resolve("radar-condig.yaml");
        if (!Files.isRegularFile(file)) return Map.of();
        try {
            Object loaded = new Yaml().load(Files.readString(file));
            if (!(loaded instanceof Map<?, ?> root)) return Map.of();
            Object project = root.get("project");
            Map<?, ?> values = project instanceof Map<?, ?> nested ? nested : root;
            java.util.Map<String, Object> result = new java.util.HashMap<>();
            values.forEach((key, value) -> result.put(String.valueOf(key), value));
            return result;
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read radar-config.yaml", error);
        }
    }

    private String projectName(Path repo) {
        String value = repo.getFileName() == null ? "" : repo.getFileName().toString();
        return value;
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
            if (process.exitValue() != 0) throw new IllegalStateException(clean(output));
            return output.trim();
        } catch (IOException error) {
            throw new IllegalStateException("git command failed: " + error.getMessage(), error);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("git command interrupted", error);
        }
    }

    private String authenticatedUrl(@Nullable String url, @Nullable String token) {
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

    private String text(@Nullable JsonNode node, @Nullable String fallback) {
        return node == null || !node.isTextual() ? fallback : node.asText();
    }

    private String clean(@Nullable String value) {
        return value == null ? "Unknown error" : value.replaceAll("\\s+", " ").trim();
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
