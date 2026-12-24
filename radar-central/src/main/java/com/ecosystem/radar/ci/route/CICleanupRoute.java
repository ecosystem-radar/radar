/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.ci.route;

import com.ecosystem.radar.ci.service.CiCleanupService;
import lombok.RequiredArgsConstructor;
import org.apache.camel.builder.RouteBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CICleanupRoute extends RouteBuilder {

    private final CiCleanupService cleanupService;

    @Value("${radar.ci.cleanup-schedule:0 0/30 * * * ?}")
    private String schedule;

    @Override
    public void configure() {
        String cron = schedule.replace(" ", "+");
        from("cron:CICleanup?schedule=" + cron)
                .routeId("CICleanup")
                .bean(cleanupService, "cleanup");
    }
}
