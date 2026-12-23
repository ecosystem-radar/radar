/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.radar.runner.config;

import com.ecosystems.EcosystemProperties;
import com.radar.runner.home.RunnerHome;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Binds ecosystem rendering paths to the runner's configured ground/cache directories. */
@Component
@RequiredArgsConstructor
public class EcosystemRunnerProperties {

    private static final Logger log = LoggerFactory.getLogger(EcosystemRunnerProperties.class);

    private final EcosystemProperties ecosystem;
    private final LocalRunnerProperties runner;
    private final RunnerHome home;

    @PostConstruct
    void apply() {
        home.initialize();
        ecosystem.setGroundDirectory(runner.getGroundDirectory());
        ecosystem.setUnitsDirectory(home.getCacheDirectory().resolve("units"));
        log.info("generated grounds directory: {}", ecosystem.getGroundDirectory().toAbsolutePath().normalize());
    }
}
