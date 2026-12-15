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

export interface Project {
  id: string
  name: string
  description?: string | null
  projectId?: string
  integrationType?: string
  folderPath?: string
  ecosystems?: number
  plans?: number
  features?: number
  builtIn?: boolean
}

export interface FeatureSummary {
  projectId?: string
  featureId: string
  name?: string
  description?: string
  scenarios?: Array<{ name?: string; steps?: number }>
}

export interface PlanSummary {
  projectId?: string
  planId?: string
  name?: string
  displayName?: string
  description?: string
  features?: Array<{ featureId: string; ecosystemId: string }>
}

export interface EcosystemSummary {
  ecosystemId: string
  name: string
  tags?: Record<string, number>
}

export interface ResourceEntry {
  path: string
  resourceId?: string
  size: number
  kind: string
  editable: boolean
}

export interface ResourceFile extends ResourceEntry {
  content?: string | null
}

export interface RuntimeEntry {
  id: string
  name: string
  version: string
  image: string
  port?: number
  description?: string
  source?: string
  builtIn?: boolean
}

export interface RunProfile {
  id: string
  kind: 'FEATURE' | 'PLAN'
  featureId?: string | null
  ecosystemId?: string | null
  planId: string
  temporaryPlanId?: string | null
  lastRunAt?: string | null
  lastRunSuccess?: boolean | null
}

export interface RunProfileRun {
  profile: RunProfile
  runId: string
}

export interface StepResult {
  keyword: string
  text: string
  status: string
  durationMs?: number
  error?: string | null
}

export interface ScenarioResult {
  name: string
  status: string
  durationMs?: number
  steps: StepResult[]
}

export interface FeatureResult {
  projectId?: string
  featureId?: string
  status: string
  durationMs?: number
  scenarios: ScenarioResult[]
}

export interface PlanFeatureResult {
  featureId: string
  ecosystemId: string
  status: string
  durationMs?: number
  featureResult?: FeatureResult | null
  error?: string | null
}

export interface PlanRunState {
  id: string
  planId?: string
  name?: string
  status: string
  startedAt?: string
  totalFeatures?: number
  completedFeatures?: number
  currentFeatureIdIndex?: number
  currentFeatureIdId?: string | null
  currentEcosystemIdId?: string | null
  features?: PlanFeatureResult[]
  featureStatuses?: PlanFeatureResult[]
  error?: string | null
  finishedAt?: string | null
  durationMs?: number
}

export interface PlanExecutionHistory {
  id: string
  projectId: string
  planId: string
  planName?: string
  status: string
  startedAt?: string
  finishedAt?: string | null
  durationMs?: number | null
  state?: PlanRunState | null
}
