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

package com.radar.runner.render;

import com.ecosystems.EcosystemProperties;
import com.ecosystems.ecosystem.model.Ecosystem;
import com.ecosystems.ecosystem.repository.EcosystemRepository;
import com.ecosystems.ecosystem.service.EcosystemService;
import com.ecosystems.ground.repository.GroundRepository;
import com.ecosystems.ground.service.GroundService;
import com.ecosystems.units.service.EcosystemUnitService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.radar.runner.config.LocalRunnerProperties;
import com.radar.runner.home.RunnerHome;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.stereotype.Service;

/** Downloads one ecosystem, loads only its unit jars in a child Spring context, and renders its ground. */
@Service
@RequiredArgsConstructor
public class GroundRenderer {

    private static final Logger log = LoggerFactory.getLogger(GroundRenderer.class);

    private final ApplicationContext parentContext;
    private final ObjectMapper json;
    private final RunnerHome home;
    private final LocalRunnerProperties runnerProperties;
    private final EcosystemRestClient ecosystems;

    public void render(String name) {
        long started = System.nanoTime();
        EcosystemRestClient.Downloaded downloaded = ecosystems.download(name);
        AnnotationConfigApplicationContext child = null;
        URLClassLoader loader = null;
        ClassLoader previous = Thread.currentThread().getContextClassLoader();
        try {
            List<SelectedUnit> selected = selectedUnits(downloaded.source());
            URL[] urls = selected.stream().map(unit -> {
                try { return unit.jar().toUri().toURL(); }
                catch (Exception error) { throw new IllegalStateException(error); }
            }).toArray(URL[]::new);
            loader = new URLClassLoader(urls, parentContext.getClassLoader());
            Thread.currentThread().setContextClassLoader(loader);

            child = new AnnotationConfigApplicationContext();
            child.setParent(parentContext);
            child.setClassLoader(loader);
            for (SelectedUnit unit : selected) {
                child.register(Class.forName(unit.serviceClass(), true, loader));
            }
            child.refresh();
            List<EcosystemUnitService> services = new ArrayList<>(
                    child.getBeansOfType(EcosystemUnitService.class).values());
            log.info("ground {}: loaded {} unit jars / {} unit services in {} ms",
                    name, selected.size(), services.size(), elapsed(started));

            EcosystemProperties properties = new EcosystemProperties();
            properties.setGroundDirectory(runnerProperties.getGroundDirectory());
            properties.setUnitsDirectory(home.getCacheDirectory().resolve("units"));
            properties.setEcosystemsDirectory(home.getRoot().resolve("tmp").resolve("ecosystems"));
            EcosystemRepository repository = new EcosystemRepository(json, properties, services);
            GroundRepository grounds = new GroundRepository(properties);
            GroundService groundService = new GroundService(new EcosystemService(repository), grounds, properties);
            Ecosystem ecosystem = repository.fromSource(downloaded.projectId(), downloaded.name(), downloaded.source());
            groundService.render(ecosystem, downloaded.resources());
            log.info("ground {}: rendered {} units, unloaded in {} ms", name, ecosystem.getUnits().size(),
                    elapsed(started));
        } catch (IOException | ClassNotFoundException error) {
            throw new IllegalStateException("cannot render ground " + name + ": " + error.getMessage(), error);
        } finally {
            Thread.currentThread().setContextClassLoader(previous);
            if (child != null) child.close();
            if (loader != null) {
                try { loader.close(); } catch (IOException ignored) { }
            }
            ecosystems.cleanup(downloaded);
        }
    }

    private List<SelectedUnit> selectedUnits(String source) throws IOException {
        Set<String> required = new LinkedHashSet<>();
        JsonNode document = json.readTree(source);
        document.fields().forEachRemaining(section -> {
            if (!section.getValue().isArray()) return;
            for (JsonNode unit : section.getValue()) {
                String type = unit.path("type").asText("");
                String version = unit.path("version").asText("");
                if (!type.isBlank() && !version.isBlank()) required.add(type + "\u0000" + version);
            }
        });
        JsonNode catalog = json.readTree(Files.readString(
                home.getCacheDirectory().resolve("units").resolve("catalog.json")));
        List<SelectedUnit> jars = new ArrayList<>();
        for (String key : required) {
            String[] parts = key.split("\u0000", 2);
            boolean found = false;
            for (JsonNode entry : catalog.path("units")) {
                if (parts[0].equals(entry.path("type").asText())
                        && parts[1].equals(entry.path("version").asText())) {
                    Path jar = home.getCacheDirectory().resolve("units").resolve(entry.path("file").asText());
                    if (!Files.isRegularFile(jar)) {
                        throw new IllegalStateException("missing unit jar " + jar);
                    }
                    jars.add(new SelectedUnit(jar, entry.path("service").asText()));
                    found = true;
                    break;
                }
            }
            if (!found) throw new IllegalStateException("no extension for unit " + parts[0] + " " + parts[1]);
        }
        return jars;
    }

    private static long elapsed(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }

    private record SelectedUnit(Path jar, String serviceClass) {
    }
}
