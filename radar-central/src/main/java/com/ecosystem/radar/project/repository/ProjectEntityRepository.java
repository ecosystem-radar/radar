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

package com.ecosystem.radar.project.repository;

import lombok.NonNull;
import com.ecosystem.radar.project.entity.ProjectEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectEntityRepository extends JpaRepository<ProjectEntity, String> {
    java.util.List<ProjectEntity> findByOrganization_Id(@NonNull String organizationId);
    java.util.Optional<ProjectEntity> findByName(@NonNull String name);
    java.util.Optional<ProjectEntity> findByOrganization_IdAndName(@NonNull String organizationId, @NonNull String name);
    java.util.List<ProjectEntity> findByRunner_IdOrderByNameAsc(@NonNull String runnerId);
}
