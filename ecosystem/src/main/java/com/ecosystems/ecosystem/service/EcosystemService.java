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

    public String source(String ecosystemId) {
        return repository.source(ecosystemId);
    }

    public String saveSource(String ecosystemId, String content) {
        return repository.saveSource(ecosystemId, content);
    }

    public String create(String ecosystemId, String content) {
        return repository.create(ecosystemId, content);
    }

    public List<ResourceEntry> resources(String ecosystemId) {
        return repository.listResources(ecosystemId);
    }

    public ResourceFile resource(String ecosystemId, String path) {
        return repository.readResource(ecosystemId, path);
    }

    public String saveResource(String ecosystemId, String path, String content) {
        return repository.saveResource(ecosystemId, path, content);
    }

    public void createResourceFolder(String ecosystemId, String path) {
        repository.createResourceFolder(ecosystemId, path);
    }

    public void deleteResourceFolder(String ecosystemId, String path) {
        repository.deleteResourceFolder(ecosystemId, path);
    }
}
