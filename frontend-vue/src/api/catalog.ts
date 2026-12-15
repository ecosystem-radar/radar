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

export const getFeatureSource = (featureId: string) =>
  api<{ featureId: string; content: string }>(`/tests-api/api/feature/source?featureId=${encodeURIComponent(featureId)}`)
export const saveFeatureSource = (featureId: string, content: string) =>
  api(`/tests-api/api/feature/source`, jsonRequest({ featureId, content }, 'PUT'))

export const getPlanSource = (planId: string) =>
  api<{ planId: string; content: string }>(`/tests-api/api/feature/plan/source?planId=${encodeURIComponent(planId)}`)
export const savePlanSource = (planId: string, content: string) =>
  api(`/tests-api/api/feature/plan/source`, jsonRequest({ planId, content }, 'PUT'))

export const getEcosystemSource = (ecosystemId: string) =>
  api<{ ecosystemId: string; name: string; content: string }>(`/launcher-api/api/ecosystems/source?ecosystemId=${encodeURIComponent(ecosystemId)}`)
export const saveEcosystemSource = (ecosystemId: string, content: string) =>
  api(`/launcher-api/api/ecosystems/source`, jsonRequest({ ecosystemId, content }, 'PUT'))

export const getTestResources = (project: string) =>
  api<ResourceEntry[]>(`/tests-api/api/resources?projectId=${encodeURIComponent(project)}`)
export const getTestResource = (project: string, path: string) =>
  api<ResourceFile>(`/tests-api/api/resources/file?projectId=${encodeURIComponent(project)}&path=${encodeURIComponent(path)}`)
export const saveTestResource = (project: string, path: string, content: string) =>
  api(`/tests-api/api/resources/file`, jsonRequest({ projectId: project, path, content }, 'PUT'))

export const getEcosystemResources = (ecosystemId: string) =>
  api<ResourceEntry[]>(`/launcher-api/api/ecosystems/resources?ecosystemId=${encodeURIComponent(ecosystemId)}`)
export const getEcosystemResource = (ecosystemId: string, path: string) =>
  api<ResourceFile>(`/launcher-api/api/ecosystems/resource?ecosystemId=${encodeURIComponent(ecosystemId)}&path=${encodeURIComponent(path)}`)
export const saveEcosystemResource = (ecosystemId: string, path: string, content: string) =>
  api(`/launcher-api/api/ecosystems/resources`, jsonRequest({ ecosystemId, path, content }))

export const createTestFolder = (project: string, path: string) =>
  api('/tests-api/api/resources/folder', jsonRequest({ projectId: project, path }))
export const deleteTestFolder = (project: string, path: string) =>
  api(`/tests-api/api/resources/folder?projectId=${encodeURIComponent(project)}&path=${encodeURIComponent(path)}`, { method: 'DELETE' })
export const createEcosystemFolder = (ecosystemId: string, path: string) =>
  api(`/launcher-api/api/ecosystems/resources/folder`, jsonRequest({ ecosystemId, path }))
export const deleteEcosystemFolder = (ecosystemId: string, path: string) =>
  api(`/launcher-api/api/ecosystems/resources/folder?ecosystemId=${encodeURIComponent(ecosystemId)}&path=${encodeURIComponent(path)}`, { method: 'DELETE' })

export const getFeatureRunProfile = (featureId: string) =>
  api<import('./types').RunProfile>(`/api/run-profiles/feature?featureId=${encodeURIComponent(featureId)}`)
export const getPlanRunProfile = (planId: string) =>
  api<import('./types').RunProfile>(`/api/run-profiles/plan?planId=${encodeURIComponent(planId)}`)
export const ensureFeatureRunProfile = (featureId: string, ecosystemId: string) =>
  api<import('./types').RunProfile>('/api/run-profiles/feature', jsonRequest({ featureId, ecosystemId }))
export const ensurePlanRunProfile = (planId: string) =>
  api<import('./types').RunProfile>('/api/run-profiles/plan', jsonRequest({ planId }))
export const startRunProfile = (id: string) =>
  api<import('./types').RunProfileRun>(`/api/run-profiles/${encodeURIComponent(id)}/run`, { method: 'POST' })
export const finishRunProfile = (id: string, success: boolean) =>
  api<import('./types').RunProfile>(`/api/run-profiles/${encodeURIComponent(id)}/finish?success=${success}`, { method: 'POST' })
export const getPlanRun = (id: string) =>
  api<import('./types').PlanRunState>(`/tests-api/api/feature/plan/runs/${encodeURIComponent(id)}`)

export const startPlan = (planId: string) =>
  api<import('./types').PlanRunState>(`/tests-api/api/feature/plan/start?planId=${encodeURIComponent(planId)}`, { method: 'POST' })

export const getPlanHistories = (projectId: string) =>
  api<import('./types').PlanExecutionHistory[]>(`/tests-api/api/feature/plan/history?projectId=${encodeURIComponent(projectId)}`)
