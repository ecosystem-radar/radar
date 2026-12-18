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
import com.ecosystem.radar.usersettings.model.SaveUserSettingsRequest;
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
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Owns the one-to-one personalization record for each logged-in user.
 *
 * <p>Personalization is modelled with typed Java classes and validated DTOs.
 * Each concern gets its own field on {@link UserSettings}; the current
 * {@code foldingSettings} tree is stored as JSONB because it is nested by
 * project and branch. Do not expose or store an arbitrary JSON bag.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional
public class UserSettingsService {

    private final UserSettingsRepository repository;
    private final UserRepository userRepository;
    private final UserSettingsMapper mapper;

    public UserSettings find(UUID userId) {
        UserSettingsEntity entity = findOrCreate(userId);
        if (entity.getFoldingSettings() == null) {
            entity.setFoldingSettings(new FoldingSettings());
            entity.setUpdatedAt(OffsetDateTime.now(ZoneOffset.UTC));
            repository.save(entity);
        }
        return mapper.fromEntityToModel(entity);
    }

    public UserSettings save(UUID userId, SaveUserSettingsRequest request) {
        if (request == null || request.getFoldingSettings() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "foldingSettings is required");
        }
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        UserSettingsEntity entity = repository.findByUser_Id(userId).orElse(null);
        if (entity == null) {
            entity = new UserSettingsEntity();
            entity.setUser(userRepository.getReferenceById(userId));
            entity.setCreatedAt(now);
        }
        entity.setFoldingSettings(normalize(request.getFoldingSettings()));
        entity.setUpdatedAt(now);
        return mapper.fromEntityToModel(repository.save(entity));
    }

    /** Removes every user's folding state for a deleted project. */
    public void removeProject(String projectId) {
        removeTreeEntries(projectId, null);
    }

    /** Removes every user's folding state for a deleted branch. */
    public void removeBranch(String projectId, UUID branchId) {
        removeTreeEntries(projectId, branchId == null ? null : branchId.toString());
    }

    private UserSettingsEntity findOrCreate(UUID userId) {
        UserSettingsEntity entity = repository.findByUser_Id(userId).orElse(null);
        if (entity != null) return entity;
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        entity = new UserSettingsEntity();
        entity.setUser(userRepository.getReferenceById(userId));
        entity.setFoldingSettings(new FoldingSettings());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return repository.save(entity);
    }

    private FoldingSettings normalize(FoldingSettings source) {
        FoldingSettings result = new FoldingSettings();
        if (source.getProjectTree() == null) return result;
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
                if (branchEntry.getValue().getExpanded() != null) {
                    for (String path : branchEntry.getValue().getExpanded()) {
                        validatePath(path);
                        expanded.add(path);
                    }
                }
                FoldingProjectTreeSettings branch = new FoldingProjectTreeSettings();
                branch.setExpanded(new ArrayList<>(expanded));
                branches.put(branchEntry.getKey(), branch);
            }
            result.getProjectTree().put(projectEntry.getKey(), branches);
        }
        return result;
    }

    private void validateKey(String value, String label) {
        if (value == null || value.isBlank() || value.length() > 128) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + label);
        }
    }

    private void validatePath(String path) {
        if (path == null || path.isBlank() || path.length() > 1024 || path.startsWith("/")
                || path.contains("\\") || path.contains("..") || path.contains("//")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid expanded folder path");
        }
    }

    private void removeTreeEntries(String projectId, String branchId) {
        List<UserSettingsEntity> changed = new ArrayList<>();
        for (UserSettingsEntity entity : repository.findAll()) {
            if (removeTreeEntry(entity, projectId, branchId)) {
                entity.setUpdatedAt(OffsetDateTime.now(ZoneOffset.UTC));
                changed.add(entity);
            }
        }
        if (!changed.isEmpty()) repository.saveAll(changed);
    }

    private boolean removeTreeEntry(UserSettingsEntity entity, String projectId, String branchId) {
        FoldingSettings settings = entity.getFoldingSettings();
        if (settings == null || settings.getProjectTree() == null) return false;
        Map<String, Map<String, FoldingProjectTreeSettings>> projectTree = settings.getProjectTree();
        if (branchId == null) {
            return projectTree.remove(projectId) != null;
        }
        Map<String, FoldingProjectTreeSettings> project = projectTree.get(projectId);
        if (project == null || project.remove(branchId) == null) return false;
        if (project.isEmpty()) projectTree.remove(projectId);
        return true;
    }
}
