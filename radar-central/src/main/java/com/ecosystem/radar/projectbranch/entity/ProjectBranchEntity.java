/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.entity;

import lombok.NonNull;
import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.projectbranch.model.ProjectBranchKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.lang.Nullable;

@Entity
@Table(name = "project_branches")
@Getter
@Setter
@NoArgsConstructor
public class ProjectBranchEntity {

    @Id
    @NonNull
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    @NonNull
    private ProjectEntity project;

    @Column(nullable = false, length = 255)
    @NonNull
    private String name;

    @Column(nullable = false, length = 16)
    @NonNull
    private String kind;

    @Column(name = "commit_id", length = 64)
    @Nullable
    private String commitId;

    @Column(name = "source_branch", length = 255)
    @Nullable
    private String sourceBranch;

    @Column(name = "merge_request", length = 1024)
    @Nullable
    private String mergeRequest;

    @Column(name = "auto_merge")
    @Nullable
    private Boolean autoMerge;

    @Column(name = "created_at", nullable = false)
    @NonNull
    private Instant createdAt;

    public String getProjectId() {
        return project.getId();
    }

    public boolean isMain() {
        return ProjectBranchKind.MAIN.equals(kind);
    }

    public boolean isCommit() {
        return ProjectBranchKind.COMMIT.equals(kind);
    }
}
