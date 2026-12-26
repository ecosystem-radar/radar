/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.service;

import com.ecosystem.radar.user.repository.UserRepository;
import com.ecosystem.radar.usersettings.entity.UserSettingsEntity;
import com.ecosystem.radar.usersettings.mapper.UserSettingsMapper;
import com.ecosystem.radar.usersettings.model.FoldingProjectTreeSettings;
import com.ecosystem.radar.usersettings.model.FoldingSettings;
import com.ecosystem.radar.usersettings.model.LayoutSettingsRequest;
import com.ecosystem.radar.usersettings.model.SaveUserSettingsRequest;
import com.ecosystem.radar.usersettings.model.SelectedFileSettings;
import com.ecosystem.radar.usersettings.model.UserSettings;
import com.ecosystem.radar.usersettings.repository.UserSettingsRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Owns the one-to-one personalization record for each logged-in user.
 *
 * <p>Personalization is modelled with typed Java classes and validated DTOs.
 * Each concern gets its own field on {@link UserSettings}; the current
 * {@code foldingSettings} and {@code selectedFiles} trees are stored as JSONB
 * because they are nested by project and branch, while global layout values
 * use ordinary columns. Do not expose or store an arbitrary JSON bag.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional
public class UserSettingsService {

    private static final int MIN_SIDEBAR_WIDTH = 200;
    private static final int MAX_SIDEBAR_WIDTH = 460;
    private static final int MIN_PLAN_PANEL_HEIGHT = 130;
    private static final int MAX_PLAN_PANEL_HEIGHT = 2000;

    private final UserSettingsRepository repository;
    private final UserRepository userRepository;
    private final UserSettingsMapper mapper;

    public UserSettings find(@NonNull String userId) {
        return mapper.fromEntityToModel(findOrCreate(userId));
    }

    public UserSettings save(@NonNull String userId, @NonNull SaveUserSettingsRequest request) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        UserSettingsEntity entity = repository.findByUser_Id(userId).orElse(null);
        if (entity == null) {
            entity = new UserSettingsEntity();
            entity.setUser(userRepository.getReferenceById(userId));
            entity.setCreatedAt(now);
        }
        if (entity.getFoldingSettings() == null) entity.setFoldingSettings(new FoldingSettings());
        if (entity.getSelectedFiles() == null) entity.setSelectedFiles(new SelectedFileSettings());
        entity.setFoldingSettings(normalize(request.getFoldingSettings()));
        entity.setSelectedFiles(normalize(request.getSelectedFiles()));
        applyLayout(entity, request.getBranchPinned(), request.getSidebarWidth(), request.getPlanPanelHeight(),
                request.getPlanPanelOpen());
        if (request.getAutoMergeMergeRequests() != null) {
            entity.setAutoMergeMergeRequests(request.getAutoMergeMergeRequests());
        }
        entity.setUpdatedAt(now);
        return mapper.fromEntityToModel(repository.save(entity));
    }

    public UserSettings saveLayout(@NonNull String userId, @NonNull LayoutSettingsRequest request) {
        UserSettingsEntity entity = findOrCreate(userId);
        boolean changed = applyLayout(entity, request.getBranchPinned(), request.getSidebarWidth(),
                request.getPlanPanelHeight(), request.getPlanPanelOpen());
        if (changed) {
            entity.setUpdatedAt(OffsetDateTime.now(ZoneOffset.UTC));
            repository.save(entity);
        }
        return mapper.fromEntityToModel(entity);
    }

    /** Removes every user's settings for a deleted project. */
    public void removeProject(@NonNull String projectId) {
        removeTreeEntries(projectId, null);
    }

    /** Removes every user's settings for a deleted branch. */
    public void removeBranch(@NonNull String projectId, @NonNull String branchId) {
        removeTreeEntries(projectId, branchId);
    }

    private UserSettingsEntity findOrCreate(@NonNull String userId) {
        UserSettingsEntity entity = repository.findByUser_Id(userId).orElse(null);
        if (entity != null) return entity;
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        entity = new UserSettingsEntity();
        entity.setUser(userRepository.getReferenceById(userId));
        entity.setFoldingSettings(new FoldingSettings());
        entity.setSelectedFiles(new SelectedFileSettings());
        entity.setBranchPinned(false);
        entity.setSidebarWidth(236);
        entity.setPlanPanelHeight(340);
        entity.setPlanPanelOpen(false);
        entity.setAutoMergeMergeRequests(false);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return repository.save(entity);
    }

    private boolean applyLayout(@NonNull UserSettingsEntity entity, @Nullable Boolean branchPinned,
                               @Nullable Integer sidebarWidth, @Nullable Integer planPanelHeight,
                               @Nullable Boolean planPanelOpen) {
        boolean changed = false;
        if (branchPinned != null) {
            entity.setBranchPinned(branchPinned);
            changed = true;
        }
        if (sidebarWidth != null) {
            entity.setSidebarWidth(Math.max(MIN_SIDEBAR_WIDTH, Math.min(MAX_SIDEBAR_WIDTH, sidebarWidth)));
            changed = true;
        }
        if (planPanelHeight != null) {
            entity.setPlanPanelHeight(Math.max(MIN_PLAN_PANEL_HEIGHT,
                    Math.min(MAX_PLAN_PANEL_HEIGHT, planPanelHeight)));
            changed = true;
        }
        if (planPanelOpen != null) {
            entity.setPlanPanelOpen(planPanelOpen);
            changed = true;
        }
        return changed;
    }

    private FoldingSettings normalize(@NonNull FoldingSettings source) {
        FoldingSettings result = new FoldingSettings();
        for (Map.Entry<String, Map<String, FoldingProjectTreeSettings>> projectEntry
                : source.getProjectTree().entrySet()) {
            validateKey(projectEntry.getKey(), "project id");
            if (projectEntry.getValue() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "projectTree branch map is required");
            }
            Map<String, FoldingProjectTreeSettings> branches = new LinkedHashMap<>();
            for (Map.Entry<String, FoldingProjectTreeSettings> branchEntry
                    : projectEntry.getValue().entrySet()) {
                validateKey(branchEntry.getKey(), "branch id");
                if (branchEntry.getValue() == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "branch folding settings are required");
                }
                Set<String> expanded = new LinkedHashSet<>();
                for (String path : branchEntry.getValue().getExpanded()) {
                    validatePath(path);
                    expanded.add(path);
                }
                FoldingProjectTreeSettings branch = new FoldingProjectTreeSettings();
                branch.setExpanded(new ArrayList<>(expanded));
                branches.put(branchEntry.getKey(), branch);
            }
            result.getProjectTree().put(projectEntry.getKey(), branches);
        }
        return result;
    }

    private void validateKey(@NonNull String value, @NonNull String label) {
        if (value.isBlank() || value.length() > 128) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + label);
        }
    }

    private void validatePath(@NonNull String path) {
        if (path.isBlank() || path.length() > 1024 || path.startsWith("/")
                || path.contains("\\") || path.contains("..") || path.contains("//")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid project path");
        }
    }

    private void removeTreeEntries(@NonNull String projectId, @Nullable String branchId) {
        List<UserSettingsEntity> changed = new ArrayList<>();
        for (UserSettingsEntity entity : repository.findAll()) {
            boolean foldingChanged = removeFoldingEntry(entity, projectId, branchId);
            boolean selectedChanged = removeSelectedFileEntry(entity, projectId, branchId);
            if (foldingChanged || selectedChanged) {
                entity.setUpdatedAt(OffsetDateTime.now(ZoneOffset.UTC));
                changed.add(entity);
            }
        }
        if (!changed.isEmpty()) repository.saveAll(changed);
    }

    private boolean removeFoldingEntry(@NonNull UserSettingsEntity entity, @NonNull String projectId,
                                       @Nullable String branchId) {
        FoldingSettings settings = entity.getFoldingSettings();
        Map<String, Map<String, FoldingProjectTreeSettings>> projectTree = settings.getProjectTree();
        if (branchId == null) {
            return projectTree.remove(projectId) != null;
        }
        Map<String, FoldingProjectTreeSettings> project = projectTree.get(projectId);
        if (project == null || project.remove(branchId) == null) return false;
        if (project.isEmpty()) projectTree.remove(projectId);
        return true;
    }

    private boolean removeSelectedFileEntry(@NonNull UserSettingsEntity entity, @NonNull String projectId,
                                            @Nullable String branchId) {
        SelectedFileSettings settings = entity.getSelectedFiles();
        Map<String, Map<String, String>> projectFiles = settings.getProjectFiles();
        if (branchId == null) {
            return projectFiles.remove(projectId) != null;
        }
        Map<String, String> project = projectFiles.get(projectId);
        if (project == null || project.remove(branchId) == null) return false;
        if (project.isEmpty()) projectFiles.remove(projectId);
        return true;
    }

    private SelectedFileSettings normalize(@NonNull SelectedFileSettings source) {
        SelectedFileSettings result = new SelectedFileSettings();
        for (Map.Entry<String, Map<String, String>> projectEntry : source.getProjectFiles().entrySet()) {
            validateKey(projectEntry.getKey(), "project id");
            if (projectEntry.getValue() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "projectFiles branch map is required");
            }
            Map<String, String> branches = new LinkedHashMap<>();
            for (Map.Entry<String, String> branchEntry : projectEntry.getValue().entrySet()) {
                validateKey(branchEntry.getKey(), "branch id");
                if (branchEntry.getValue() == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "selected file path is required");
                }
                validatePath(branchEntry.getValue());
                branches.put(branchEntry.getKey(), branchEntry.getValue());
            }
            result.getProjectFiles().put(projectEntry.getKey(), branches);
        }
        return result;
    }
}
