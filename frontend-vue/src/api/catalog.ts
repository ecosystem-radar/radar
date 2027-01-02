/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */

import { api, jsonRequest } from './client'
import type { EcosystemSummary, Feature, Plan, Project, ProjectBranch, ProjectResource, ProjectResourceFile, RuntimeEntry, UserSettings, FoldingSettings, SelectedFileSettings } from './types'

export const getProjects = () => api<Project[]>('/api/projects')
export const getBranches = (projectId: string) =>
  api<ProjectBranch[]>(`/api/projects/${encodeURIComponent(projectId)}/branches`)
export const createBranch = (projectId: string, name: string, autoMerge?: boolean) =>
  api<ProjectBranch>(`/api/projects/${encodeURIComponent(projectId)}/branches`, jsonRequest({ name, autoMerge }))
export const updateBranchAutoMerge = (projectId: string, branchId: string, autoMerge: boolean) =>
  api<ProjectBranch>(`/api/projects/${encodeURIComponent(projectId)}/branches/${encodeURIComponent(branchId)}`, jsonRequest({ autoMerge }, 'PATCH'))
export const deleteBranch = (projectId: string, branchId: string) =>
  api(`/api/projects/${encodeURIComponent(projectId)}/branches/${encodeURIComponent(branchId)}`, { method: 'DELETE' })
export const mergeBranch = (projectId: string, branchId: string, targetBranchId?: string) => {
  const query = targetBranchId ? `?targetBranchId=${encodeURIComponent(targetBranchId)}` : ''
  return api<ProjectBranch>(`/api/projects/${encodeURIComponent(projectId)}/branches/${encodeURIComponent(branchId)}/merge${query}`, { method: 'POST' })
}
export const pushBranch = (projectId: string, branchId: string) =>
  api<ProjectBranch>(`/api/projects/${encodeURIComponent(projectId)}/branches/${encodeURIComponent(branchId)}/push`, { method: 'POST' })
export const pullBranch = (projectId: string, branchId: string) =>
  api<ProjectBranch>(`/api/projects/${encodeURIComponent(projectId)}/branches/${encodeURIComponent(branchId)}/pull`, { method: 'POST' })

export const getFeatures = (branchId: string) =>
  api<Feature[]>(`/tests-api/api/feature/catalog?branchId=${encodeURIComponent(branchId)}`)
export const getPlans = (branchId: string) =>
  api<Plan[]>(`/tests-api/api/feature/plan/plans?branchId=${encodeURIComponent(branchId)}`)
export const getEcosystems = (branchId: string) =>
  api<EcosystemSummary[]>(`/launcher-api/api/ecosystems?branchId=${encodeURIComponent(branchId)}`)
export const getRuntimes = () => api<RuntimeEntry[]>('/api/runtimes')
export const getUserSettings = () => api<UserSettings>('/api/user-settings')
export const saveUserSettings = (settings: UserSettings) =>
  api<UserSettings>('/api/user-settings', jsonRequest(settings, 'PUT'))
export const saveLayoutSettings = (settings: { branchPinned?: boolean; sidebarWidth?: number; planPanelHeight?: number; planPanelOpen?: boolean }) =>
  api<UserSettings>('/api/user-settings/layout', jsonRequest(settings, 'PATCH'))

export const createRuntime = (body: unknown) => api('/api/runtimes', jsonRequest(body))
export const deleteRuntime = (id: string) => api(`/api/runtimes/${encodeURIComponent(id)}`, { method: 'DELETE' })

export const getFeatureSource = (featureId: string, branchId: string) =>
  api<{ featureId: string; content: string }>(`/tests-api/api/feature/source?featureId=${encodeURIComponent(featureId)}&branchId=${encodeURIComponent(branchId)}`)
export const saveFeatureSource = (featureId: string, content: string, branchId: string) =>
  api(`/tests-api/api/feature/source?branchId=${encodeURIComponent(branchId)}`, jsonRequest({ featureId, content }, 'PUT'))
export const createFeatureSource = (featureId: string, content: string, branchId: string) =>
  api(`/tests-api/api/feature/source?branchId=${encodeURIComponent(branchId)}`, jsonRequest({ featureId, content }, 'POST'))

export const getPlanSource = (planId: string, branchId: string) =>
  api<{ planId: string; content: string }>(`/tests-api/api/feature/plan/source?planId=${encodeURIComponent(planId)}&branchId=${encodeURIComponent(branchId)}`)
export const savePlanSource = (planId: string, content: string, branchId: string) =>
  api(`/tests-api/api/feature/plan/source?branchId=${encodeURIComponent(branchId)}`, jsonRequest({ planId, content }, 'PUT'))
export const createPlanSource = (planId: string, content: string, branchId: string) =>
  api(`/tests-api/api/feature/plan/source?branchId=${encodeURIComponent(branchId)}`, jsonRequest({ planId, content }, 'POST'))

export const getEcosystemSource = (ecosystemId: string, branchId: string) =>
  api<{ ecosystemId: string; name: string; content: string }>(`/launcher-api/api/ecosystems/source?ecosystemId=${encodeURIComponent(ecosystemId)}&branchId=${encodeURIComponent(branchId)}`)
export const saveEcosystemSource = (ecosystemId: string, content: string, branchId: string) =>
  api<{ ecosystemId: string; name: string; content: string }>(`/launcher-api/api/ecosystems/source?branchId=${encodeURIComponent(branchId)}`, jsonRequest({ ecosystemId, content }, 'PUT'))
export const createEcosystemSource = (ecosystemId: string, content: string, branchId: string) =>
  api<{ ecosystemId: string; name: string; content: string }>(`/launcher-api/api/ecosystems/source?branchId=${encodeURIComponent(branchId)}`, jsonRequest({ ecosystemId, content }, 'POST'))

export const getProjectResources = (resourceId: string, branchId: string) =>
  api<ProjectResource[]>(`/api/project-resources?resourceId=${encodeURIComponent(resourceId)}&branchId=${encodeURIComponent(branchId)}`)
export const getProjectFolders = (resourceId: string, branchId: string) =>
  api<string[]>(`/api/project-resources/folders?resourceId=${encodeURIComponent(resourceId)}&branchId=${encodeURIComponent(branchId)}`)
export const getProjectResource = (resourceId: string, branchId: string) =>
  api<ProjectResourceFile>(`/api/project-resources/file?resourceId=${encodeURIComponent(resourceId)}&branchId=${encodeURIComponent(branchId)}`)
export const saveProjectResource = (resourceId: string, content: string, branchId: string) =>
  api(`/api/project-resources/file?branchId=${encodeURIComponent(branchId)}`, jsonRequest({ resourceId, content }, 'PUT'))
export const createProjectResourceFile = (resourceId: string, branchId: string, content = '') =>
  api(`/api/project-resources/file?branchId=${encodeURIComponent(branchId)}`, jsonRequest({ resourceId, content }, 'POST'))
export const createProjectResourceFolder = (resourceId: string, branchId: string) =>
  api(`/api/project-resources/folder?branchId=${encodeURIComponent(branchId)}`, jsonRequest({ resourceId }))
export const renameProjectResourceFolder = (resourceId: string, name: string, branchId: string) =>
  api(`/api/project-resources/folder?branchId=${encodeURIComponent(branchId)}`, jsonRequest({ resourceId, name }, 'PUT'))
export const deleteProjectResourceFolder = (resourceId: string, branchId: string) =>
  api(`/api/project-resources/folder?resourceId=${encodeURIComponent(resourceId)}&branchId=${encodeURIComponent(branchId)}`, { method: 'DELETE' })

export const startFeature = (featureId: string, ecosystemId: string, branchId: string) =>
  api<import('./types').PlanExecutionHistory>(`/tests-api/api/feature/plan/start-feature?featureId=${encodeURIComponent(featureId)}&ecosystemId=${encodeURIComponent(ecosystemId)}&branchId=${encodeURIComponent(branchId)}`, { method: 'POST' })
export const getPlanHistory = (id: string) =>
  api<import('./types').PlanExecutionHistory>(`/tests-api/api/feature/plan/history/${encodeURIComponent(id)}`)

export const startPlan = (planId: string, branchId: string) =>
  api<import('./types').PlanExecutionHistory>(`/tests-api/api/feature/plan/start?planId=${encodeURIComponent(planId)}&branchId=${encodeURIComponent(branchId)}`, { method: 'POST' })

export const getPlanHistories = (projectId: string, branchId: string) =>
  api<import('./types').PlanExecutionHistory[]>(`/tests-api/api/feature/plan/history?projectId=${encodeURIComponent(projectId)}&branchId=${encodeURIComponent(branchId)}`)
