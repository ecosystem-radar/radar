/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.project.service;

import lombok.NonNull;
import com.ecosystem.radar.project.git.GitProjectService;
import com.ecosystem.radar.project.repository.ProjectEntityRepository;
import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystems.radar.HelloWorldProject;
import com.ecosystems.radar.RadarProject;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Makes sure the bundled project folders are real local Git checkouts. */
@Component
@RequiredArgsConstructor
public class RadarProjectInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RadarProjectInitializer.class);
    private final ProjectEntityRepository projects;
    private final GitProjectService git;
    private final ProjectBranchRepository branches;

    @Override
    public void run(@NonNull ApplicationArguments args) {
        initialize(RadarProject.ID);
        initialize(HelloWorldProject.ID);
    }

    private void initialize(String projectId) {
        projects.findById(projectId).ifPresent(project -> {
            ProjectBranchEntity main = branches
                    .findFirstByProject_IdAndKindOrderByCreatedAtAsc(project.getId(), "main").orElse(null);
            if (main == null) return;
            try {
                Path repo = git.repositoryPath(project.getId(), main.getId());
                if (!Files.isDirectory(repo)) {
                    log.warn("{} branch folder is missing: {}", project.getName(), repo);
                    return;
                }
                git.initializeLocal(project.getId(), main.getId(), main.getName(), project.getName(), false);
            } catch (RuntimeException error) {
                log.warn("cannot initialize {} Git repository: {}", project.getName(), error.getMessage());
            }
        });
    }
}
