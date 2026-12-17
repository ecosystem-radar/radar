/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.repository;

import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectBranchRepository extends JpaRepository<ProjectBranchEntity, UUID> {

    List<ProjectBranchEntity> findByProject_IdOrderByCreatedAtAsc(String projectId);

    Optional<ProjectBranchEntity> findFirstByProject_IdAndMainTrueOrderByCreatedAtAsc(String projectId);

    Optional<ProjectBranchEntity> findByIdAndProject_Id(UUID id, String projectId);

    boolean existsByProject_IdAndName(String projectId, String name);

    Optional<ProjectBranchEntity> findByProject_IdAndName(String projectId, String name);
}
