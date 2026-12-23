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

package com.radar.runner.extensions;

import com.radar.runner.home.RunnerPaths;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Loads extension jars for one ground/feature and drops the classloader afterwards. */
@Service
@RequiredArgsConstructor
public class ExtensionLoader {

    private static final Logger log = LoggerFactory.getLogger(ExtensionLoader.class);

    private final RunnerPaths paths;

    public LoadedExtensions load(String kind) {
        Path directory = paths.getCacheDirectory().resolve(kind);
        List<URL> urls = new ArrayList<>();
        try (var paths = Files.walk(directory)) {
            paths.filter(path -> path.toString().endsWith(".jar")).forEach(path -> {
                try { urls.add(path.toUri().toURL()); } catch (IOException ignored) { }
            });
        } catch (IOException error) {
            throw new IllegalStateException("cannot read " + kind + " extension cache", error);
        }
        long started = System.nanoTime();
        URLClassLoader loader = new URLClassLoader(urls.toArray(URL[]::new), getClass().getClassLoader());
        int classes = 0;
        for (URL url : urls) {
            Path jar;
            try {
                jar = Path.of(url.toURI());
            } catch (Exception error) {
                continue;
            }
            try (JarFile archive = new JarFile(jar.toFile())) {
                classes += archive.stream().filter(entry -> entry.getName().endsWith(".class")).count();
            } catch (Exception ignored) { }
        }
        log.info("{} extensions loaded: {} jars, {} classes in {} ms", kind, urls.size(), classes,
                (System.nanoTime() - started) / 1_000_000);
        return new LoadedExtensions(loader, urls.size(), classes, started);
    }

    public record LoadedExtensions(URLClassLoader loader, int jars, int classes, long started) implements AutoCloseable {
        @Override
        public void close() {
            try {
                loader.close();
            } catch (IOException ignored) { }
            log.info("extensions unloaded: {} jars, {} classes, {} ms", jars, classes,
                    (System.nanoTime() - started) / 1_000_000);
        }
    }
}
