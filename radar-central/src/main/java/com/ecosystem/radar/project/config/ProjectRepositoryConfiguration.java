/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.project.config;

import com.ecosystems.radar.RadarProperties;
import com.ecosystems.radar.project.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class ProjectRepositoryConfiguration {

    @Bean
    ProjectRepository projectRepository(RadarProperties properties) {
        return new ProjectRepository(properties.getProjectsDirectory());
    }
}
