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

package com.ecosystems.ground.repository;

import lombok.NonNull;
import com.ecosystems.EcosystemProperties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/** Filesystem repository for generated grounds. */
@Repository
@RequiredArgsConstructor
public class GroundRepository {

    private final EcosystemProperties properties;

    public Path groundDirectory(@NonNull String ecosystem) {
        return properties.getGroundDirectory().toAbsolutePath().normalize().resolve(ecosystem);
    }

    public Path composeFile(@NonNull String ecosystem) {
        return groundDirectory(ecosystem).resolve("docker-compose.yml");
    }

    public boolean exists(@NonNull String ecosystem) {
        return Files.isRegularFile(composeFile(ecosystem));
    }

    public void delete(@NonNull String ecosystem) {
        Path directory = groundDirectory(ecosystem);
        if (!Files.isDirectory(directory)) return;
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException error) {
            throw new IllegalStateException("cannot delete ground " + ecosystem + ": " + error.getMessage(), error);
        }
    }

    public List<Path> listGrounds() {
        Path root = properties.getGroundDirectory().toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> directories = Files.list(root)) {
            return directories.filter(Files::isDirectory)
                    .sorted()
                    .toList();
        } catch (IOException error) {
            throw new IllegalStateException("cannot list grounds: " + error.getMessage(), error);
        }
    }
}
