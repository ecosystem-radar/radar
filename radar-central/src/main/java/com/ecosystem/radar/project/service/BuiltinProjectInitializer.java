/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.project.service;

import com.ecosystem.radar.project.git.GitProjectService;
import com.ecosystem.radar.project.repository.ProjectEntityRepository;
import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystems.radar.BuiltinProject;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Makes sure the built-in project folder is a real local Git checkout. */
@Component
@RequiredArgsConstructor
public class BuiltinProjectInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BuiltinProjectInitializer.class);
    private final ProjectEntityRepository projects;
    private final GitProjectService git;
    private final ProjectBranchRepository branches;

    @Override
    public void run(ApplicationArguments args) {
        projects.findById(BuiltinProject.ID).ifPresent(project -> {
            ProjectBranchEntity main = branches
                    .findFirstByProject_IdAndMainTrueOrderByCreatedAtAsc(project.getId()).orElse(null);
            if (main == null) return;
            try {
                Path repo = git.repositoryPath(project.getId(), main.getId());
                if (!Files.isDirectory(repo)) {
                    log.warn("built-in project branch folder is missing: {}", repo);
                    return;
                }
                git.initializeLocal(project.getId(), main.getId(), main.getName(), project.getName(), false);
            } catch (RuntimeException error) {
                log.warn("cannot initialize built-in project Git repository: {}", error.getMessage());
            }
        });
    }
}
