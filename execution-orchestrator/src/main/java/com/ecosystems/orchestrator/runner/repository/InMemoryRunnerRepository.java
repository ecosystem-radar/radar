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

package com.ecosystems.orchestrator.runner.repository;

import com.ecosystems.orchestrator.runner.model.RunnerInstance;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryRunnerRepository implements RunnerRepository {

    private final ConcurrentMap<String, RunnerInstance> runners = new ConcurrentHashMap<>();

    @Override
    public List<RunnerInstance> findAll() {
        return List.copyOf(runners.values());
    }

    @Override
    public Optional<RunnerInstance> findByName(String name) {
        return Optional.ofNullable(runners.get(name));
    }

    @Override
    public RunnerInstance save(RunnerInstance runner) {
        runners.put(runner.getName(), runner);
        return runner;
    }
}
