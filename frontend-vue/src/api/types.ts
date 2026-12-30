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
  integrationType?: string
  folderPath?: string
  runnerId?: string | null
  ecosystems?: number
  plans?: number
  features?: number
  sizeBytes?: number
  canDelete?: boolean
}

export interface RunnerProject {
  id: string
  name: string
}

export interface Runner {
  id: string
  name: string
  type: string
  status: string
  defaultRunner: boolean
  createdAt?: string
  attachedAt?: string | null
  lastSeenAt?: string | null
  projects: RunnerProject[]
}

export interface ProjectBranch {
  id: string
  name: string
  kind: 'normal' | 'main' | 'commit'
  writable: boolean
  commitId?: string | null
  commitMessage?: string | null
  sourceBranch?: string | null
  mergeRequest?: string | null
  mergeRequestUrl?: string | null
  buildStatus?: string | null
  autoMerge?: boolean | null
  createdAt?: string | null
  buildStartedAt?: string | null
  buildFinishedAt?: string | null
  pipelineUrl?: string | null
}

export interface Feature {
  featureId: string
  name?: string
  description?: string
  scenarios?: Array<{ name?: string; steps?: Array<{ keyword?: string; text?: string; line?: number }>; onFailSteps?: Array<{ keyword?: string; text?: string; line?: number }> }>
  imports?: Array<{ packageName?: string; version?: string }>
  runtime?: string
  aliases?: Record<string, string>
}

export interface Plan {
  planId?: string
  projectId?: string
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

export interface ProjectResource {
  path: string
  resourceId?: string
  size: number
  kind: string
  editable: boolean
}

export interface ProjectResourceFile extends ProjectResource {
  content?: string | null
}

export interface RuntimeEntry {
  id: string
  name: string
  version: string
  image: string
  port?: number
  healthPath?: string
  executePath?: string
  description?: string
  source?: string
  builtIn?: boolean
  tags?: string[]
}

export interface Attachment {
  uuid: string
  name: string
  type: string
  body: string
}

export interface StepExecutionResult {
  keyword: string
  text: string
  status: string
  durationMs?: number
  error?: string | null
  errorMessage?: string[] | null
  attachments?: Attachment[] | null
  stepCrashException?: string | null
  line?: number | null
}

export interface ScenarioExecutionResult {
  name: string
  status: string
  durationMs?: number
  steps: StepExecutionResult[]
  onFailSteps?: StepExecutionResult[]
}

export interface FeatureExecutionResult {
  featureId?: string
  status: string
  durationMs?: number
  scenarios: ScenarioExecutionResult[]
}

export interface PlanFeatureExecutionResult {
  featureId: string
  ecosystemId: string
  status: string
  durationMs?: number
  featureResult?: FeatureExecutionResult | null
  error?: string | null
}

export interface PlanRunState {
  id: string
  planId?: string
  branchId?: string
  name?: string
  status: string
  startedAt?: string
  totalFeatures?: number
  completedFeatures?: number
  currentFeatureIndex?: number
  currentFeatureId?: string | null
  currentEcosystemId?: string | null
  features?: PlanFeatureExecutionResult[]
  featureStatuses?: PlanFeatureExecutionResult[]
  error?: string | null
  finishedAt?: string | null
  durationMs?: number
}

export interface PlanExecutionHistory {
  id: string
  planId: string
  branchId?: string
  planName?: string
  status: string
  startedAt?: string
  finishedAt?: string | null
  durationMs?: number | null
  state?: PlanRunState | null
}

export interface FoldingProjectTreeSettings {
  expanded?: string[]
}

export interface FoldingSettings {
  projectTree?: Record<string, Record<string, FoldingProjectTreeSettings>>
}

export interface SelectedFileSettings {
  projectFiles?: Record<string, Record<string, string>>
}

export interface UserSettings {
  foldingSettings: FoldingSettings
  selectedFiles: SelectedFileSettings
  branchPinned?: boolean
  sidebarWidth?: number
  planPanelHeight?: number
  planPanelOpen?: boolean
  autoMergeMergeRequests?: boolean
}
