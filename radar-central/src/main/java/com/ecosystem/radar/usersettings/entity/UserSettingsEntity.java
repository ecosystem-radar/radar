/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.entity;

import com.ecosystem.radar.user.entity.UserEntity;
import com.ecosystem.radar.usersettings.model.FoldingSettings;
import com.ecosystem.radar.usersettings.model.SelectedFileSettings;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Per-user personalization. The JSONB columns store the typed folding and selected-file
 * settings; future personalization gets its own typed field/column rather than an
 * arbitrary JSON bag.
 */
@Entity
@Table(name = "user_settings")
@Getter
@Setter
@NoArgsConstructor
public class UserSettingsEntity {

    @Id
    @NonNull
    private String id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    @NonNull
    private UserEntity user;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "folding_settings", nullable = false, columnDefinition = "jsonb")
    @NonNull
    private FoldingSettings foldingSettings;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "selected_files", nullable = false, columnDefinition = "jsonb")
    @NonNull
    private SelectedFileSettings selectedFiles;

    @Column(name = "branch_pinned", nullable = false)
    private boolean branchPinned;

    @Column(name = "sidebar_width", nullable = false)
    private int sidebarWidth = 236;

    @Column(name = "plan_panel_height", nullable = false)
    private int planPanelHeight = 340;

    @Column(name = "plan_panel_open", nullable = false)
    private boolean planPanelOpen;

    @Column(name = "auto_merge_merge_requests", nullable = false)
    private boolean autoMergeMergeRequests;

    @Column(name = "created_at", nullable = false)
    @NonNull
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    @NonNull
    private OffsetDateTime updatedAt;

    @PrePersist
    void assignId() {
        if (id == null) id = UUID.randomUUID().toString();
    }
}
