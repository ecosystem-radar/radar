/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.config;

import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystems.radar.project.ProjectBranchContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Puts the selected branch on the request thread and rejects unknown branch ids. */
@Component
@RequiredArgsConstructor
public class BranchContextFilter extends OncePerRequestFilter {

    private final ProjectBranchRepository branches;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String value = request.getParameter("branchId");
        if (value == null || value.isBlank()) {
            value = request.getHeader("X-Radar-Branch-Id");
        }
        UUID branchId = null;
        if (value != null && !value.isBlank()) {
            try {
                branchId = UUID.fromString(value.trim());
            } catch (IllegalArgumentException error) {
                response.sendError(HttpStatus.BAD_REQUEST.value(), "invalid branchId");
                return;
            }
            if (!branches.existsById(branchId)) {
                response.sendError(HttpStatus.NOT_FOUND.value(), "branch not found");
                return;
            }
        }
        try {
            if (branchId != null) {
                ProjectBranchContext.set(branchId.toString());
            }
            chain.doFilter(request, response);
        } finally {
            ProjectBranchContext.clear();
        }
    }
}
