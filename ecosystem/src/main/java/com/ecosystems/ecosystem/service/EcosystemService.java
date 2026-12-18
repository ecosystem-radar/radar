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

import lombok.NonNull;
import com.ecosystems.ecosystem.repository.EcosystemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EcosystemService {

    private final EcosystemRepository repository;

    public String source(@NonNull String ecosystemId, @NonNull String branchId) {
        return repository.source(ecosystemId, branchId);
    }

    public String saveSource(@NonNull String ecosystemId, @NonNull String content, @NonNull String branchId) {
        return repository.saveSource(ecosystemId, content, branchId);
    }

    public String create(@NonNull String ecosystemId, @NonNull String content, @NonNull String branchId) {
        return repository.create(ecosystemId, content, branchId);
    }

}
