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

import com.ecosystems.ecosystem.model.ResourceEntry;
import com.ecosystems.ecosystem.model.ResourceFile;
import java.util.List;
import com.ecosystems.ecosystem.repository.EcosystemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EcosystemService {

    private final EcosystemRepository repository;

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

    public List<ResourceEntry> resources(String ecosystem, String projectId) {
        return repository.listResources(ecosystem, projectId);
    }

    public ResourceFile resource(String ecosystem, String path) {
        return repository.readResource(ecosystem, path);
    }

    public ResourceFile resource(String ecosystem, String path, String projectId) {
        return repository.readResource(ecosystem, path, projectId);
    }

    public String saveResource(String ecosystem, String path, String content) {
        return repository.saveResource(ecosystem, path, content);
    }

    public String saveResource(String ecosystem, String path, String content, String projectId) {
        return repository.saveResource(ecosystem, path, content, projectId);
    }

    public void createResourceFolder(String ecosystem, String path) {
        repository.createResourceFolder(ecosystem, path);
    }

    public void createResourceFolder(String ecosystem, String path, String projectId) {
        repository.createResourceFolder(ecosystem, path, projectId);
    }

    public void deleteResourceFolder(String ecosystem, String path) {
        repository.deleteResourceFolder(ecosystem, path);
    }

    public void deleteResourceFolder(String ecosystem, String path, String projectId) {
        repository.deleteResourceFolder(ecosystem, path, projectId);
    }
}
