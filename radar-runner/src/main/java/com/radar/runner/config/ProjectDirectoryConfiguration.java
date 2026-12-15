/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.radar.runner.config;

import com.ecosystems.ecosystem.ProjectDirectoryResolver;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The runner renders downloaded ecosystems; it has no database project lookup. */
@Configuration
public class ProjectDirectoryConfiguration {

    @Bean
    ProjectDirectoryResolver projectDirectoryResolver() {
        return new ProjectDirectoryResolver() {
            @Override
            public List<String> projectIds() {
                throw new IllegalStateException("project lookup is not available in the runner");
            }

            @Override
            public Optional<Path> projectRoot(String projectId) {
                throw new IllegalStateException("project lookup is not available in the runner: " + projectId);
            }
        };
    }
}
