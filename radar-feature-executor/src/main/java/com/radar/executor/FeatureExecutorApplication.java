/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.radar.executor;

import com.ecosystems.radar.RadarProperties;
import com.ecosystems.radar.project.ProjectRepository;
import com.ecosystems.radar.feature.model.FeatureResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;

@SpringBootApplication(scanBasePackages = "com.ecosystems.radar")
@EnableConfigurationProperties(RadarProperties.class)
public class FeatureExecutorApplication {

    @Bean
    ProjectRepository projectRepository(RadarProperties properties) {
        return new ProjectRepository(properties.getProjectsDirectory());
    }

    public static void main(String[] args) {
        Path work = Path.of(env("WORK", "/work"));
        Path result = Path.of(env("RESULT", "/result/result.json"));
        String featurePath = env("FEATURE", "/00000000-0000-0000-0000-000000000001/tests/features/radar/http.rfl");
        String branchId = env("BRANCH", "");
        if (branchId.isBlank()) throw new IllegalStateException("BRANCH is required");
        String normalizedFeature = featurePath.startsWith("/") ? featurePath.substring(1) : featurePath;
        String projectId = normalizedFeature.contains("/") ? normalizedFeature.substring(0, normalizedFeature.indexOf('/')) : "";
        com.ecosystems.radar.project.ProjectBranchContext.set(branchId);
        System.setProperty("radar.projects-directory", work.resolve("projects").toString());
        System.setProperty("radar.tests-directory",
                work.resolve("projects").resolve(projectId).resolve(branchId).resolve("tests").toString());
        System.setProperty("radar.graphql-url", env("GRAPHQL_URL", "http://radar-graphql-router:4000/"));
        System.setProperty("radar.orchestrator-url", "http://unused");
        System.setProperty("radar.ecosystem-url", "http://unused");
        int exit = 0;
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(FeatureExecutorApplication.class)
                .web(WebApplicationType.NONE).run(args)) {
            FeatureExecutorService executor = new FeatureExecutorService(context, context.getBean(ObjectMapper.class));
            try {
                FeatureResult featureResult = executor.run(featurePath);
                write(result, featureResult);
            } finally {
                executor.close();
            }
        } catch (Exception error) {
            exit = 2;
            try {
                Files.createDirectories(result.toAbsolutePath().getParent());
                new ObjectMapper().writeValue(result.toFile(), Map.of(
                        "status", "ERROR", "error", String.valueOf(error.getMessage())));
            } catch (Exception ignored) {
                // best effort
            }
        }
        if (exit != 0) System.exit(exit);
    }

    private static void write(Path result, FeatureResult value) throws Exception {
        Files.createDirectories(result.toAbsolutePath().getParent());
        Path tmp = result.getParent().resolve("result.json.tmp");
        new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), value);
        Files.move(tmp, result, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }
}
