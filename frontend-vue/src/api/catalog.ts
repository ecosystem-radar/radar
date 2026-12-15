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

import { api, jsonRequest } from './client'
import type { EcosystemSummary, FeatureSummary, PlanSummary, Project, ResourceEntry, ResourceFile, RuntimeEntry } from './types'

export const getProjects = () => api<Project[]>('/api/projects')
export const getFeatures = () => api<FeatureSummary[]>('/tests-api/api/feature/catalog')
export const getPlans = () => api<PlanSummary[]>('/tests-api/api/feature/plan/plans')
export const getEcosystems = () => api<EcosystemSummary[]>('/launcher-api/api/ecosystems')
export const getRuntimes = () => api<RuntimeEntry[]>('/api/runtimes')

export const createRuntime = (body: unknown) => api('/api/runtimes', jsonRequest(body))
export const deleteRuntime = (id: string) => api(`/api/runtimes/${encodeURIComponent(id)}`, { method: 'DELETE' })

export const getFeatureSource = (feature: string) =>
  api<{ feature: string; content: string }>(`/tests-api/api/feature/source?feature=${encodeURIComponent(feature)}`)
export const saveFeatureSource = (feature: string, content: string) =>
  api(`/tests-api/api/feature/source`, jsonRequest({ feature, content }, 'PUT'))

export const getPlanSource = (plan: string) =>
  api<{ plan: string; content: string }>(`/tests-api/api/feature/plan/source?plan=${encodeURIComponent(plan)}`)
export const savePlanSource = (plan: string, content: string) =>
  api(`/tests-api/api/feature/plan/source`, jsonRequest({ plan, content }, 'PUT'))

export const getEcosystemSource = (ecosystem: string, projectId: string) =>
  api<{ ecosystem: string; projectId: string; content: string }>(`/launcher-api/api/ecosystems/source?ecosystem=${encodeURIComponent(ecosystem)}&projectId=${encodeURIComponent(projectId)}`)
export const saveEcosystemSource = (ecosystem: string, projectId: string, content: string) =>
  api(`/launcher-api/api/ecosystems/source`, jsonRequest({ name: ecosystem, projectId, content }, 'PUT'))

export const getTestResources = (project: string) =>
  api<ResourceEntry[]>(`/tests-api/api/resources?projectId=${encodeURIComponent(project)}`)
export const getTestResource = (project: string, path: string) =>
  api<ResourceFile>(`/tests-api/api/resources/file?projectId=${encodeURIComponent(project)}&path=${encodeURIComponent(path)}`)
export const saveTestResource = (project: string, path: string, content: string) =>
  api(`/tests-api/api/resources/file`, jsonRequest({ projectId: project, path, content }, 'PUT'))

export const getEcosystemResources = (ecosystem: string, project?: string) =>
  api<ResourceEntry[]>(`/launcher-api/api/ecosystems/${encodeURIComponent(ecosystem)}/resources${project ? `?projectId=${encodeURIComponent(project)}` : ''}`)
export const getEcosystemResource = (ecosystem: string, path: string, project?: string) =>
  api<ResourceFile>(`/launcher-api/api/ecosystems/${encodeURIComponent(ecosystem)}/resource?path=${encodeURIComponent(path)}${project ? `&projectId=${encodeURIComponent(project)}` : ''}`)
export const saveEcosystemResource = (ecosystem: string, path: string, content: string, project?: string) =>
  api(`/launcher-api/api/ecosystems/${encodeURIComponent(ecosystem)}/resources`, jsonRequest({ path, content, ...(project ? { projectId: project } : {}) }))

export const createTestFolder = (project: string, path: string) =>
  api('/tests-api/api/resources/folder', jsonRequest({ projectId: project, path }))
export const deleteTestFolder = (project: string, path: string) =>
  api(`/tests-api/api/resources/folder?projectId=${encodeURIComponent(project)}&path=${encodeURIComponent(path)}`, { method: 'DELETE' })
export const createEcosystemFolder = (ecosystem: string, path: string, project?: string) =>
  api(`/launcher-api/api/ecosystems/${encodeURIComponent(ecosystem)}/resources/folder`, jsonRequest({ path, ...(project ? { projectId: project } : {}) }))
export const deleteEcosystemFolder = (ecosystem: string, path: string, project?: string) =>
  api(`/launcher-api/api/ecosystems/${encodeURIComponent(ecosystem)}/resources/folder?path=${encodeURIComponent(path)}${project ? `&projectId=${encodeURIComponent(project)}` : ''}`, { method: 'DELETE' })

export const getFeatureRunProfile = (feature: string) =>
  api<import('./types').RunProfile>(`/api/run-profiles/feature?feature=${encodeURIComponent(feature)}`)
export const getPlanRunProfile = (plan: string) =>
  api<import('./types').RunProfile>(`/api/run-profiles/plan?plan=${encodeURIComponent(plan)}`)
export const ensureFeatureRunProfile = (feature: string, ecosystem: string) =>
  api<import('./types').RunProfile>('/api/run-profiles/feature', jsonRequest({ feature, ecosystem }))
export const ensurePlanRunProfile = (plan: string) =>
  api<import('./types').RunProfile>('/api/run-profiles/plan', jsonRequest({ plan }))
export const startRunProfile = (id: string) =>
  api<import('./types').RunProfileRun>(`/api/run-profiles/${encodeURIComponent(id)}/run`, { method: 'POST' })
export const finishRunProfile = (id: string, success: boolean) =>
  api<import('./types').RunProfile>(`/api/run-profiles/${encodeURIComponent(id)}/finish?success=${success}`, { method: 'POST' })
export const getPlanRun = (id: string) =>
  api<import('./types').PlanRunState>(`/tests-api/api/feature/plan/runs/${encodeURIComponent(id)}`)

export const startPlan = (plan: string) =>
  api<import('./types').PlanRunState>(`/tests-api/api/feature/plan/start?plan=${encodeURIComponent(plan)}`, { method: 'POST' })

export const getPlanHistories = (projectId: string) =>
  api<import('./types').PlanExecutionHistory[]>(`/tests-api/api/feature/plan/history?projectId=${encodeURIComponent(projectId)}`)
