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
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/runner")
@RequiredArgsConstructor
public class CacheController {
    private final HubCacheService cache;
    private final RunnerPaths paths;

    @GetMapping("/cache")
    public Map<String, Object> cache() {
        HubCacheService.CacheResult result = cache.status();
        return Map.of("config", paths.getConfigFile().toString(), "directory", paths.getCacheDirectory().toString(),
                "unitJars", result.unitJars(), "stepJars", result.stepJars(), "libraryJars", result.libraryJars(), "bytes", result.bytes());
    }
}
