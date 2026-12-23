/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.radar.runner.config;

import com.ecosystems.radar.project.ProjectRepository;
import com.radar.runner.home.RunnerPaths;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The runner renders downloaded ecosystems; it has no database project lookup. */
@Configuration
@RequiredArgsConstructor
public class ProjectDirectoryConfiguration {

    private final RunnerPaths paths;

    @Bean
    ProjectRepository projectRepository() {
        return new ProjectRepository(paths.getProjectsDirectory());
    }
}
