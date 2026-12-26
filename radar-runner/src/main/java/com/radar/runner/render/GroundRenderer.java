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

import com.ecosystems.ecosystem.model.EcosystemUnitReference;
import com.ecosystems.ecosystem.service.EcosystemService;
import com.ecosystems.ground.model.Ground;
import com.ecosystems.ground.service.GroundService;
import com.ecosystems.radar.project.ProjectRepository;
import com.ecosystems.units.service.EcosystemUnitService;
import com.radar.runner.extensions.UnitCatalogEntry;
import com.radar.runner.extensions.UnitCatalogService;
import com.radar.runner.home.RunnerPaths;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.NonNull;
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
    private final RunnerPaths paths;
    private final EcosystemService ecosystemService;
    private final UnitCatalogService unitCatalog;
    private final GroundService grounds;
    private final EcosystemRestClient downloads;

    public Ground render(@NonNull String ecosystemId, @NonNull String branchId) {
        return render(ecosystemId, branchId, Map.of());
    }

    public Ground render(@NonNull String ecosystemId, @NonNull String branchId,
                         @NonNull Map<String, String> variables) {
        ProjectRepository groundProjects = new ProjectRepository(paths.getGroundDirectory());
        String projectId = groundProjects.projectId(ecosystemId);
        String name = groundProjects.name(ecosystemId);
        groundProjects.createBranchRoot(projectId, branchId);
        Path directory = groundProjects.projectRoot(projectId, branchId).resolve("rendered_ground");
        return renderInternal(ecosystemId, name, branchId, directory, variables);
    }

    private Ground renderInternal(String ecosystemId, String name, String branchId, Path directory,
                                  Map<String, String> variables) {
        long started = System.nanoTime();
        EcosystemRestClient.Downloaded downloaded = downloads.download(ecosystemId, branchId);
        String source = RunVariableTemplate.resolve(downloaded.source(), variables);
        AnnotationConfigApplicationContext child = null;
        URLClassLoader loader = null;
        ClassLoader previous = Thread.currentThread().getContextClassLoader();
        try {
            List<SelectedUnit> selected = selectedUnits(source);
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

            Ground ground = grounds.render(ecosystemService.fromSource(
                    downloaded.projectId(), name, source, services),
                    downloaded.resources(), directory);
            log.info("ground {}: rendered {} units at {}; classloader ready to close after {} ms",
                    name, services.size(), ground.getDirectory(), elapsed(started));
            return ground;
        } catch (ClassNotFoundException error) {
            throw new IllegalStateException("cannot render ground " + name + ": " + error.getMessage(), error);
        } finally {
            Thread.currentThread().setContextClassLoader(previous);
            if (child != null) child.close();
            if (loader != null) {
                try { loader.close(); } catch (IOException ignored) { }
            }
            downloads.cleanup(downloaded);
        }
    }

    private List<SelectedUnit> selectedUnits(String source) {
        Set<EcosystemUnitReference> required = ecosystemService.unitReferences(source);
        List<UnitCatalogEntry> catalog = unitCatalog.units();
        List<SelectedUnit> jars = new ArrayList<>();
        for (EcosystemUnitReference unit : required) {
            UnitCatalogEntry entry = catalog.stream()
                    .filter(candidate -> unit.getType().equals(candidate.getType())
                            && unit.getVersion().equals(candidate.getVersion()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "no extension for unit " + unit.getType() + " " + unit.getVersion()));
            Path jar = paths.getCacheDirectory().resolve("units").resolve(entry.getFile());
            if (!Files.isRegularFile(jar)) {
                throw new IllegalStateException("missing unit jar " + jar);
            }
            jars.add(new SelectedUnit(jar, entry.getService()));
        }
        return jars;
    }

    private static long elapsed(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }

    private record SelectedUnit(Path jar, String serviceClass) {
    }
}
