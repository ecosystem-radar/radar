/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.repository;

import lombok.NonNull;
import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectBranchRepository extends JpaRepository<ProjectBranchEntity, String> {

    List<ProjectBranchEntity> findByProject_IdOrderByCreatedAtAsc(@NonNull String projectId);

    Optional<ProjectBranchEntity> findFirstByProject_IdAndMainTrueOrderByCreatedAtAsc(@NonNull String projectId);

    Optional<ProjectBranchEntity> findByIdAndProject_Id(@NonNull String id, @NonNull String projectId);

    boolean existsByProject_IdAndName(@NonNull String projectId, @NonNull String name);

    Optional<ProjectBranchEntity> findByProject_IdAndName(@NonNull String projectId, @NonNull String name);
}
