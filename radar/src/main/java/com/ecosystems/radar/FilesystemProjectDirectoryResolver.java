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

package com.ecosystems.radar;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Filesystem project lookup used where the central database is not available. */
public class FilesystemProjectDirectoryResolver implements ProjectDirectoryResolver {

    private final RadarProperties properties;

    public FilesystemProjectDirectoryResolver(RadarProperties properties) {
        this.properties = properties;
    }

    @Override
    public List<String> projectIds() {
        Path root = properties.getProjectsDirectory().toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> paths = Files.list(root)) {
            return paths.filter(Files::isDirectory)
                    .map(path -> path.getFileName().toString())
                    .sorted()
                    .toList();
        } catch (IOException error) {
            throw new IllegalStateException("cannot list projects: " + error.getMessage(), error);
        }
    }

    @Override
    public Optional<Path> projectRoot(String projectId) {
        Path root = properties.getProjectsDirectory().toAbsolutePath().normalize().resolve(projectId).normalize();
        return Files.isDirectory(root) ? Optional.of(root) : Optional.empty();
    }
}
