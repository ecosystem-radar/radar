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

import com.ecosystems.radar.ProjectPathService;
import com.ecosystems.radar.feature.model.Feature;
import com.ecosystems.radar.feature.model.FeatureResult;
import com.ecosystems.radar.feature.model.StepImport;
import com.ecosystems.radar.feature.service.FeatureParserService;
import com.ecosystems.radar.feature.service.FeatureRunRegistry;
import com.ecosystems.radar.feature.service.StepExecutorService;
import com.ecosystems.radar.feature.service.TestFeatureService;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.ecosystems.radar.scansteps.model.ScanStep;
import com.ecosystems.radar.scansteps.model.StepDefinition;
import com.ecosystems.radar.scansteps.registry.ScanStepRegistry;
import com.ecosystems.radar.scansteps.repository.TestStepResourcesRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.ApplicationContext;
import org.springframework.context.support.GenericApplicationContext;

/** Loads each imported step in its own classloader together with its libraries. */
public class FeatureExecutorService {

    private final ApplicationContext root;
    private final ObjectMapper json;
    private final Path stepsRoot;
    private final Path librariesRoot;
    private final List<LoadedStep> loadedSteps = new ArrayList<>();
    private final List<GenericApplicationContext> contexts = new ArrayList<>();
    private final List<URLClassLoader> loaders = new ArrayList<>();

    public FeatureExecutorService(ApplicationContext root, ObjectMapper json) {
        this.root = root;
        this.json = json;
        this.stepsRoot = Path.of(env("STEPS", "/steps"));
        this.librariesRoot = Path.of(env("LIBRARIES", "/libraries"));
    }

    public FeatureResult run(String featurePath) throws IOException {
        FeatureParserService parser = root.getBean(FeatureParserService.class);
        Path file = Path.of(env("WORK", "/work")).resolve("projects")
                .resolve(featurePath).resolveSibling(featurePath.isEmpty() ? "" : "");
        // The feature path is project-relative; resolve it under tests/features.
        String project = featurePath.contains("/") ? featurePath.substring(0, featurePath.indexOf('/')) : featurePath;
        String relative = featurePath.contains("/") ? featurePath.substring(featurePath.indexOf('/') + 1) : "";
        String workspace = "";
        if (relative.startsWith(".drafts/")) {
            int end = relative.indexOf('/', ".drafts/".length());
            if (end < 0) throw new IOException("invalid draft feature path: " + featurePath);
            workspace = relative.substring(0, end);
            relative = relative.substring(end + 1);
        }
        Path resolved = Path.of(env("WORK", "/work")).resolve("projects").resolve(project)
                .resolve(workspace).resolve("tests/features").resolve(relative).normalize();
        Feature feature = parser.parse(resolved);
        loadSteps(feature);

        ScanStepRegistry registry = new ScanStepRegistry(loadedSteps.stream().map(step -> (ScanStep) step).toList());
        StepExecutorService executor = new StepExecutorService(registry);
        TestFeatureService service = new TestFeatureService(parser, executor,
                root.getBean(ProjectPathService.class),
                root.getBean(TestStepResourcesRepository.class),
                registry, root.getBean(FeatureRunRegistry.class));
        return service.run(featurePath);
    }

    private void loadSteps(Feature feature) throws IOException {
        JsonNode stepCatalog = readCatalog(stepsRoot.resolve("catalog.json"), "steps");
        JsonNode libraryCatalog = readCatalog(librariesRoot.resolve("catalog.json"), "libraries");
        Map<String, JsonNode> libraryEntries = new HashMap<>();
        libraryCatalog.forEach(entry -> libraryEntries.put(entry.path("name").asText() + ":"
                + entry.path("version").asText(), entry));
        for (StepImport stepImport : feature.getImports()) {
            JsonNode entry = findStep(stepCatalog, stepImport);
            if (entry == null) throw new IllegalStateException("step is not available in cache: " + stepImport.asText());
            String file = entry.path("file").asText();
            if (file.startsWith("steps/")) file = file.substring("steps/".length());
            Path stepJar = stepsRoot.resolve(file).normalize();
            List<URL> urls = new ArrayList<>();
            for (JsonNode library : entry.path("libraries")) {
                JsonNode libraryEntry = libraryEntries.get(library.asText());
                if (libraryEntry == null) throw new IllegalStateException("library is not cached: " + library.asText());
                urls.add(librariesRoot.resolve(libraryEntry.path("file").asText()).normalize().toUri().toURL());
            }
            urls.add(stepJar.toUri().toURL());
            URLClassLoader loader = new URLClassLoader(urls.toArray(URL[]::new),
                    FeatureExecutorService.class.getClassLoader());
            loaders.add(loader);
            ClassLoader previous = Thread.currentThread().getContextClassLoader();
            Thread.currentThread().setContextClassLoader(loader);
            try {
                AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
                context.setParent(root);
                context.setClassLoader(loader);
                for (JsonNode library : entry.path("libraries")) {
                    JsonNode libraryEntry = libraryEntries.get(library.asText());
                    Path libraryJar = librariesRoot.resolve(libraryEntry.path("file").asText()).normalize();
                    registerAnnotated(context, loader, libraryJar);
                }
                registerAnnotated(context, loader, stepJar);
                context.refresh();
                contexts.add(context);
                context.getBeansOfType(ScanStep.class).values().forEach(step ->
                        loadedSteps.add(new LoadedStep(step, loader)));
            } finally {
                Thread.currentThread().setContextClassLoader(previous);
            }
        }
    }

    private void registerAnnotated(AnnotationConfigApplicationContext context, ClassLoader loader, Path jar)
            throws IOException {
        try (JarFile archive = new JarFile(jar.toFile())) {
            archive.stream().filter(entry -> !entry.isDirectory() && entry.getName().endsWith(".class")
                            && !entry.getName().equals("module-info.class")
                            && !entry.getName().endsWith("/module-info.class"))
                    .forEach(entry -> {
                        String name = entry.getName().substring(0, entry.getName().length() - 6)
                                .replace('/', '.');
                        try {
                            Class<?> type = Class.forName(name, false, loader);
                            if (java.lang.reflect.Modifier.isAbstract(type.getModifiers())) return;
                            if (ScanStep.class.isAssignableFrom(type)
                                    || type.isAnnotationPresent(org.springframework.stereotype.Service.class)
                                    || type.isAnnotationPresent(org.springframework.stereotype.Repository.class)
                                    || type.isAnnotationPresent(org.springframework.stereotype.Component.class)) {
                                context.register(type);
                            }
                        } catch (ClassNotFoundException | LinkageError ignored) {
                            // optional dependency or module metadata
                        }
                    });
        }
    }

    private JsonNode findStep(JsonNode catalog, StepImport wanted) {
        for (JsonNode entry : catalog) {
            if (entry.path("package").asText().equals(wanted.getPackageName())
                    && entry.path("version").asText().equals(wanted.getVersion())) return entry;
        }
        return null;
    }

    private JsonNode readCatalog(Path path, String field) throws IOException {
        JsonNode root = json.readTree(Files.readString(path));
        return root.path(field);
    }

    public void close() {
        contexts.forEach(GenericApplicationContext::close);
        loaders.forEach(loader -> {
            try { loader.close(); } catch (IOException ignored) { }
        });
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }

    /** Keeps the step's TCCL active while its definition/resources are read. */
    private static final class LoadedStep implements ScanStep {
        private final ScanStep delegate;
        private final ClassLoader loader;

        private LoadedStep(ScanStep delegate, ClassLoader loader) {
            this.delegate = delegate;
            this.loader = loader;
        }

        @Override
        public StepDefinition getStepDefinition() {
            ClassLoader previous = Thread.currentThread().getContextClassLoader();
            Thread.currentThread().setContextClassLoader(loader);
            try { return delegate.getStepDefinition(); }
            finally { Thread.currentThread().setContextClassLoader(previous); }
        }

        @Override
        public void execute(ScanContext context) {
            ClassLoader previous = Thread.currentThread().getContextClassLoader();
            Thread.currentThread().setContextClassLoader(loader);
            try { delegate.execute(context); }
            finally { Thread.currentThread().setContextClassLoader(previous); }
        }
    }
}
