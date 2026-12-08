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

package com.ecosystems.ecosystem.service;

import com.ecosystems.ecosystem.model.Ecosystem;
import com.ecosystems.ecosystem.model.ResourceEntry;
import com.ecosystems.ecosystem.model.ResourceFile;
import com.ecosystems.ecosystem.repository.EcosystemRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EcosystemService {

    private final EcosystemRepository repository;

    public List<Ecosystem> list() {
        return repository.list().stream()
                .map(item -> repository.load(item.getProjectId(), item.getName()))
                .toList();
    }

    public Ecosystem get(String ecosystem) {
        return repository.load(ecosystem);
    }

    public String projectId(String ecosystem) {
        return repository.projectIdFor(ecosystem);
    }

    public String source(String ecosystem) {
        return repository.source(ecosystem);
    }

    public String source(String ecosystem, String projectId) {
        return repository.source(ecosystem, projectId);
    }

    public String saveSource(String ecosystem, String content) {
        return repository.saveSource(ecosystem, content);
    }

    public String saveSource(String ecosystem, String content, String projectId) {
        return repository.saveSource(ecosystem, content, projectId);
    }

    public void delete(String ecosystem) {
        repository.delete(ecosystem);
    }

    public String create(String ecosystem, String content, String projectId) {
        return repository.create(ecosystem, content, projectId);
    }

    public List<ResourceEntry> resources(String ecosystem) {
        return repository.listResources(ecosystem);
    }

    public ResourceFile resource(String ecosystem, String path) {
        return repository.readResource(ecosystem, path);
    }

    public String saveResource(String ecosystem, String path, String content) {
        return repository.saveResource(ecosystem, path, content);
    }
}
