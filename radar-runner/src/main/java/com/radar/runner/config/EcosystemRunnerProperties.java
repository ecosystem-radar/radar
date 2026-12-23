/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.radar.runner.config;

import com.ecosystems.EcosystemProperties;
import com.radar.runner.home.RunnerHome;
import com.radar.runner.home.RunnerPaths;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Binds ecosystem unit paths to the runner's configured cache directory. */
@Component
@RequiredArgsConstructor
public class EcosystemRunnerProperties {

    private static final Logger log = LoggerFactory.getLogger(EcosystemRunnerProperties.class);

    private final EcosystemProperties ecosystem;
    private final RunnerPaths paths;
    private final RunnerHome home;

    @PostConstruct
    void apply() {
        home.initialize();
        ecosystem.setUnitsDirectory(paths.getCacheDirectory().resolve("units"));
        log.info("runner grounds directory: {}", paths.getGroundDirectory().toAbsolutePath().normalize());
    }
}
