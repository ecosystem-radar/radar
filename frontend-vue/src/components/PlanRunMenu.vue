<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>

  Licensed under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License.
  You may obtain a copy of the License at

      http://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing, software
  distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  See the License for the specific language governing permissions and
  limitations under the License.
-->
<template>
  <aside ref="panel" v-if="embedded || entries.length" class="plan-run-panel" :class="{ 'is-collapsed': !embedded && !panelOpen, 'is-embedded': embedded }" :style="embedded ? undefined : { '--plan-run-height': `${panelHeight}px` }">
    <div v-if="!embedded && panelOpen" class="plan-run-resizer" role="separator" tabindex="0" aria-orientation="horizontal" aria-label="Resize plan history" @pointerdown="startHeightResize" @keydown="resizeHeightKey"></div>
    <header v-if="!embedded" class="plan-run-panel-head">
      <div class="plan-run-panel-title">
        <div class="plan-run-tabs" role="tablist" aria-label="Plan panel">
          <button class="plan-run-tab" :class="{ 'is-active': activeTab === 'runs' }" type="button" role="tab" :aria-selected="activeTab === 'runs'" @click="activeTab = 'runs'">Runs</button>
          <button class="plan-run-tab" :class="{ 'is-active': activeTab === 'results' }" type="button" role="tab" :aria-selected="activeTab === 'results'" @click="activeTab = 'results'">Results</button>
          <button class="plan-run-tab" :class="{ 'is-active': activeTab === 'attachments' }" type="button" role="tab" :aria-selected="activeTab === 'attachments'" @click="activeTab = 'attachments'">Attachments</button>
        </div>
        <span v-if="runningEntries.length" class="plan-run-running-summary" :title="runningEntries.length === 1 ? runningEntries[0].planName : `${runningEntries.length} running plans`">
          <span class="plan-run-spinner"></span>
          <span v-if="runningEntries.length === 1">{{ runningEntries[0].planName }}</span>
          <span v-else>{{ runningEntries.length }} running</span>
        </span>
      </div>
      <div class="plan-run-panel-actions">
        <button class="icon-button plan-run-panel-toggle" type="button" :title="panelOpen ? 'Collapse' : 'Expand'" :aria-label="panelOpen ? 'Collapse plan history' : 'Expand plan history'" :aria-expanded="panelOpen" @click="togglePanel"><AppIcon name="chevron" :size="12" class="plan-run-chevron" :class="{ 'is-open': panelOpen }" /></button>
      </div>
    </header>
    <header v-else class="plan-run-panel-head plan-run-embedded-head">
      <div class="plan-run-panel-title">
        <AppIcon name="radar" :size="14" />
        <div class="plan-run-tabs" role="tablist" aria-label="Project runs">
          <button class="plan-run-tab" :class="{ 'is-active': activeTab === 'runs' }" type="button" role="tab" :aria-selected="activeTab === 'runs'" @click="activeTab = 'runs'">Runs</button>
          <button class="plan-run-tab" :class="{ 'is-active': activeTab === 'results' }" type="button" role="tab" :aria-selected="activeTab === 'results'" @click="activeTab = 'results'">Results</button>
          <button class="plan-run-tab" :class="{ 'is-active': activeTab === 'attachments' }" type="button" role="tab" :aria-selected="activeTab === 'attachments'" @click="activeTab = 'attachments'">Attachments</button>
        </div>
      </div>
      <span v-if="runningEntries.length" class="plan-run-embedded-status">
        <span class="plan-run-spinner"></span>{{ runningEntries.length }} running
      </span>
      <span v-else class="plan-run-embedded-status is-idle">No running plans</span>
    </header>
    <div v-if="embedded || panelOpen" class="plan-run-tree">
      <template v-if="activeTab === 'runs'">
        <div v-if="embedded && !visibleEntries.length" class="plan-run-note">No plan runs yet.</div>
      <div v-for="entry in visibleEntries" :key="entry.planId" class="plan-run-node">
        <button class="plan-run-row plan-run-plan-row" type="button" :aria-expanded="isOpen(entry.planId)" @click="togglePlan(entry.planId)">
          <AppIcon name="chevron" :size="11" class="plan-run-chevron" :class="{ 'is-open': isOpen(entry.planId) }" />
          <span class="plan-run-status" :class="statusClass(planStatus(entry))"><AppIcon v-if="planStatus(entry) === 'PASSED'" name="check2-all" :size="11" /><AppIcon v-else-if="planStatus(entry) === 'FAILED'" name="x" :size="11" /><span v-else-if="planStatus(entry) === 'RUNNING'" class="plan-run-spinner"></span><span v-else class="plan-run-dot"></span></span>
          <AppIcon name="file-play" :size="14" tree class="plan-run-plan-icon" />
          <span class="plan-run-name">{{ entry.planName }}</span>
          <span class="plan-run-when">{{ historyMeta(entry) }}</span>
          <span class="plan-run-count">{{ entry.state?.completedFeatures ?? 0 }}/{{ entry.state?.totalFeatures ?? entry.features.length }}</span>
        </button>
        <div v-if="isOpen(entry.planId)" class="plan-run-children">
          <div v-if="!entry.history" class="plan-run-note">Not run yet. Press play to execute this plan.</div>
          <template v-else>
            <div v-for="(item, index) in entry.features" :key="`${entry.planId}-${item.featureId}`" class="plan-run-node">
              <button class="plan-run-row" type="button" :aria-expanded="isFeatureOpen(entry.planId, item.featureId)" @click="toggleFeature(entry.planId, item.featureId)">
                <AppIcon name="chevron" :size="11" class="plan-run-chevron" :class="{ 'is-open': isFeatureOpen(entry.planId, item.featureId) }" />
                <span class="plan-run-status" :class="statusClass(featureStatus(item))"><AppIcon v-if="featureStatus(item) === 'PASSED'" name="check" :size="11" /><AppIcon v-else-if="featureStatus(item) === 'FAILED'" name="x" :size="11" /><span v-else-if="featureStatus(item) === 'RUNNING'" class="plan-run-spinner"></span><span v-else class="plan-run-dot"></span></span>
                <AppIcon name="scroll" :size="13" tree class="plan-run-feature-icon" />
                <span class="plan-run-name">{{ featureName(item.featureId) }}</span>
                <span class="plan-run-feature-meta">
                  <span class="plan-run-count plan-run-step-count" :title="`${scenarioCount(item)} scenarios`">{{ scenarioCount(item) }} scenarios</span>
                  <span class="plan-run-time">{{ durationText(item.durationMs) }}</span>
                </span>
              </button>
              <div v-if="isFeatureOpen(entry.planId, item.featureId)" class="plan-run-children">
                <div v-if="featureStatus(item) === 'RUNNING'" class="plan-run-note">Running…</div>
                <div v-else-if="!scenariosFor(item).length" class="plan-run-note">{{ featureStatus(item) === 'NOT_RUN' ? 'Waiting…' : 'No scenarios' }}</div>
                <div v-for="(scenario, scenarioIndex) in scenariosFor(item)" :key="`${entry.planId}-${index}-${scenarioIndex}`" class="plan-run-node">
                  <button class="plan-run-row plan-run-scenario-row" type="button" :aria-expanded="isScenarioOpen(entry.planId, item.featureId, scenarioIndex)" @click="toggleScenario(entry.planId, item.featureId, scenarioIndex)">
                    <AppIcon name="chevron" :size="11" class="plan-run-chevron" :class="{ 'is-open': isScenarioOpen(entry.planId, item.featureId, scenarioIndex) }" />
                    <span class="plan-run-status" :class="statusClass(scenarioStatus(scenario))"><AppIcon v-if="scenarioStatus(scenario) === 'PASSED'" name="check" :size="11" /><AppIcon v-else-if="scenarioStatus(scenario) === 'FAILED'" name="x" :size="11" /><span v-else-if="scenarioStatus(scenario) === 'RUNNING'" class="plan-run-spinner"></span><span v-else class="plan-run-dot"></span></span>
                    <AppIcon name="radar" :size="12" tree class="plan-run-scenario-icon" />
                    <span class="plan-run-name">{{ scenario.name }}</span>
                    <span class="plan-run-feature-meta">
                      <span class="plan-run-count plan-run-step-count" :title="`${scenarioStepCount(scenario)} steps`">{{ scenarioStepCount(scenario) }} steps</span>
                      <span class="plan-run-time">{{ durationText(scenario.durationMs) }}</span>
                    </span>
                  </button>
                  <div v-if="isScenarioOpen(entry.planId, item.featureId, scenarioIndex)" class="plan-run-children">
                    <div v-if="!scenario.steps?.length" class="plan-run-note">No steps</div>
                    <button v-for="(step, stepIndex) in scenario.steps" :key="`${entry.planId}-${index}-${scenarioIndex}-${stepIndex}`" class="plan-run-row plan-run-step" type="button" title="Open step result" @click="openStepResult(entry.planId, item.featureId, scenarioIndex, false, stepIndex)">
                      <span class="plan-run-step-space"></span>
                      <span class="plan-run-status" :class="statusClass(step.status)"><AppIcon v-if="step.status === 'PASSED'" name="check" :size="10" /><AppIcon v-else-if="step.status === 'FAILED'" name="x" :size="10" /><span v-else class="plan-run-dot"></span></span>
                      <span class="plan-run-step-text"><b>{{ step.keyword }}</b> {{ displayStepText(step.text, item.featureId) }}</span>
                      <span class="plan-run-time">{{ durationText(step.durationMs) }}</span>
                    </button>
                    <template v-if="scenario.onFailSteps?.length">
                      <div class="plan-run-note" title="Diagnostics that ran after the scenario failed">On fail diagnostics</div>
                      <button v-for="(step, stepIndex) in scenario.onFailSteps" :key="`${entry.planId}-${index}-${scenarioIndex}-on-fail-${stepIndex}`" class="plan-run-row plan-run-step" type="button" title="Open step result" @click="openStepResult(entry.planId, item.featureId, scenarioIndex, true, stepIndex)">
                        <span class="plan-run-step-space"></span>
                        <span class="plan-run-status" :class="statusClass(step.status)"><AppIcon v-if="step.status === 'PASSED'" name="check" :size="10" /><AppIcon v-else-if="step.status === 'FAILED'" name="x" :size="10" /><span v-else class="plan-run-dot"></span></span>
                        <span class="plan-run-step-text"><b>{{ step.keyword }}</b> {{ displayStepText(step.text, item.featureId) }}</span>
                        <span class="plan-run-time">{{ durationText(step.durationMs) }}</span>
                      </button>
                    </template>
                  </div>
                </div>
              </div>
            </div>
          </template>
        </div>
      </div>
      </template>
      <template v-else-if="activeTab === 'results'">
        <div v-if="selectedResult" class="plan-run-result-readout">
          <div class="plan-run-result-readout-path"><span class="plan-run-result-readout-label">branch:</span> {{ branchLabel(selectedResult.branchId) }}</div>
          <div class="plan-run-result-readout-path"><span class="plan-run-result-readout-label">ecosystem:</span> <RouterLink class="plan-run-result-readout-link" :to="ecosystemFileRoute(selectedResult.ecosystemId, selectedResult.branchId)">{{ relativePath(selectedResult.ecosystemId) }}</RouterLink></div>
          <div class="plan-run-result-readout-path"><span class="plan-run-result-readout-label">step:</span> <RouterLink class="plan-run-result-readout-link" :to="featureFileRoute(selectedResult.featureId, selectedResult.branchId, selectedStepLine)">{{ relativePath(selectedResult.featureId) }}<span v-if="selectedStepLine" class="plan-run-result-readout-line-number">:{{ selectedStepLine }}</span></RouterLink></div>
          <div class="plan-run-result-readout-gap"></div>
          <div v-if="!selectedStepLine || !selectedErrorLines.length" class="plan-run-result-readout-step" :class="statusClass(selectedResult.step.status)">
            <span><b>{{ selectedResult.step.keyword }}</b> {{ displayStepText(selectedResult.step.text, selectedResult.featureId) }}</span>
          </div>
          <div class="plan-run-result-readout-gap"></div>
          <div class="plan-run-result-readout-status" :class="statusClass(selectedResult.step.status)">
            <span>{{ selectedResult.step.status === 'PASSED' ? 'SUCCESS' : selectedResult.step.status }}</span>
            <span v-if="durationText(selectedResult.step.durationMs)" class="plan-run-result-readout-time">{{ durationText(selectedResult.step.durationMs) }}</span>
          </div>
          <div v-if="selectedErrorLines.length" class="plan-run-result-readout-errors">
            <template v-if="selectedStepLine">
              <RouterLink v-for="(line, index) in selectedErrorLines" :key="index" class="plan-run-result-readout-error-link" :to="featureFileRoute(selectedResult.featureId, selectedResult.branchId, selectedStepLine)" :title="`Open feature at line ${selectedStepLine}`">
                <span class="plan-run-result-readout-error-location">{{ selectedStepLocation }}</span><span class="plan-run-result-readout-error-separator"> &gt; </span><span class="plan-run-result-readout-error-step"><b>{{ selectedResult.step.keyword }}</b> {{ displayStepText(selectedResult.step.text, selectedResult.featureId) }}</span><span class="plan-run-result-readout-error-separator">: </span><span class="plan-run-result-readout-error-line">{{ line }}</span>
              </RouterLink>
            </template>
            <template v-else>
              <div v-for="(line, index) in selectedErrorLines" :key="index">{{ line }}</div>
            </template>
          </div>
          <div v-if="selectedResult.step.stepCrashException" class="plan-run-result-readout-crash">
            <div>STEP CRASH</div>
            <div>{{ selectedResult.step.stepCrashException }}</div>
          </div>
          <div v-if="selectedAttachments.length" class="plan-run-result-readout-attachments">
            <span>attachments:</span>
            <button v-for="attachment in selectedAttachments" :key="attachment.uuid" type="button" class="plan-run-attachment-link" @click="openAttachment(attachment.uuid)">{{ attachmentLabel(attachment) }}</button>
          </div>
        </div>
      </template>
      <template v-else>
        <div v-if="selectedResult && selectedAttachments.length" class="plan-run-attachment-view">
          <div class="plan-run-attachment-tabs">
            <button v-for="attachment in selectedAttachments" :key="attachment.uuid" type="button" class="plan-run-attachment-tab" :class="{ 'is-active': selectedAttachment?.uuid === attachment.uuid }" @click="selectedAttachmentUuid = attachment.uuid">{{ attachmentLabel(attachment) }}</button>
          </div>
          <div v-if="selectedAttachment" class="plan-run-attachment-content">
            <img v-if="isImageAttachment(selectedAttachment)" :src="attachmentImageUrl(selectedAttachment)" :alt="selectedAttachment.name">
            <pre v-else>{{ attachmentText(selectedAttachment) }}</pre>
          </div>
        </div>
      </template>
    </div>
  </aside>
</template>
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'
import { getFeatures, getPlanHistories, getPlans } from '../api/catalog'
import type { Attachment, Feature, PlanExecutionHistory, PlanFeatureExecutionResult, PlanRunState, Plan, ScenarioExecutionResult, StepExecutionResult } from '../api/types'
import { useProjectBranch } from '../composables/useProjectBranch'
import { useLayoutSettings } from '../composables/useLayoutSettings'

const props = withDefaults(defineProps<{ project: string; plan?: string; onlyPlan?: string; onlyPlanName?: string; includeTemporary?: boolean; reveal?: number; focusPlan?: string; open?: boolean; context?: number; embedded?: boolean }>(), { includeTemporary: false, reveal: 0, open: false, embedded: false })
const emit = defineEmits<{ 'update:open': [value: boolean] }>()
const projectRef = computed(() => props.project || '')
const { branches, branchId } = useProjectBranch(projectRef)
const { layout, load: loadLayout, update: updateLayout } = useLayoutSettings()
interface Entry {
  planId: string
  planName: string
  history: PlanExecutionHistory | null
  state: PlanRunState | null
  features: PlanFeatureExecutionResult[]
}
interface ResultRow {
  key: string
  branchId: string
  ecosystemId: string
  featureId: string
  featureName: string
  scenarioIndex: number
  scenarioName: string
  stepIndex: number
  step: StepExecutionResult
  onFail: boolean
}
interface ResultGroup {
  entry: Entry
  rows: ResultRow[]
}
const plans = ref<Plan[]>([])
const featureCatalog = ref<Feature[]>([])
const histories = ref<PlanExecutionHistory[]>([])
const error = ref('')
const activeTab = ref<'runs' | 'results' | 'attachments'>('runs')
const selectedResultKey = ref('')
const selectedAttachmentUuid = ref('')
const panel = ref<HTMLElement | null>(null)
const panelOpen = computed({ get: () => props.open, set: (value: boolean) => emit('update:open', value) })

function togglePanel() {
  const value = !panelOpen.value
  panelOpen.value = value
  void updateLayout({ planPanelOpen: value })
}
const panelHeight = ref(340)
const openPlans = reactive<Record<string, boolean>>({})
const runningEntries = computed(() => entries.value.filter((entry) => isRunningEntry(entry)))

function isRunningEntry(entry: Entry) {
  return ['QUEUED', 'RUNNING', 'STOPPING'].includes(entry.history?.status || entry.state?.status || '')
}

const visibleEntries = computed<Entry[]>(() => {
  if (!props.embedded) return entries.value
  return entries.value
    .filter((entry) => Boolean(entry.history))
    .sort((a, b) => {
      const runningDifference = Number(isRunningEntry(b)) - Number(isRunningEntry(a))
      if (runningDifference !== 0) return runningDifference
      return (Date.parse(b.history?.startedAt || '') || 0) - (Date.parse(a.history?.startedAt || '') || 0)
    })
})
const openFeatures = reactive<Record<string, boolean>>({})
const openScenarios = reactive<Record<string, boolean>>({})
let timer: ReturnType<typeof setTimeout> | null = null
let alive = true

function matchesProject(plan: Plan) {
  const path = plan.planId || ''
  return path.startsWith(`/${props.project}/`)
}

function featuresFor(plan: Plan): PlanFeatureExecutionResult[] {
  return (plan.features || []).map((feature) => ({ featureId: feature.featureId, ecosystemId: feature.ecosystemId, status: 'NOT_RUN', featureResult: null, error: null }))
}

const entries = computed<Entry[]>(() => {
  const map = new Map<string, Entry>()
  const selected = props.onlyPlan || props.plan || ''
  if (!selected || !props.onlyPlan) {
    for (const plan of plans.value.filter(matchesProject)) {
      const path = plan.planId || ''
      if (!path) continue
      if (props.onlyPlan && path !== props.onlyPlan) continue
      map.set(path, { planId: path, planName: plan.displayName || plan.name || path, history: null, state: null, features: featuresFor(plan) })
    }
  }
  for (const history of histories.value) {
    if (!String(history.planId || '').startsWith(`/${props.project}/`)) continue
    if (!props.includeTemporary && !props.onlyPlan && (history.planId.includes('/tmp/') || history.planId.endsWith('-tmp-plan.yaml'))) continue
    if (selected && history.planId !== selected) continue
    const plan = plans.value.find((item) => (item.planId) === history.planId)
    const existing = map.get(history.planId)
    if (existing?.history) {
      const existingStarted = Date.parse(existing.history.startedAt || '') || 0
      const nextStarted = Date.parse(history.startedAt || '') || 0
      if (existingStarted >= nextStarted) continue
    }
    const state = history.state || null
    const features = state?.featureStatuses || state?.features || (plan ? featuresFor(plan) : [])
    map.set(history.planId, { planId: history.planId, planName: history.planName || state?.name || plan?.displayName || plan?.name || history.planId, history, state, features })
  }
  if (props.onlyPlan && !map.has(props.onlyPlan)) {
    const name = props.onlyPlanName || props.onlyPlan.split('/').pop() || props.onlyPlan
    map.set(props.onlyPlan, { planId: props.onlyPlan, planName: name, history: null, state: null, features: [] })
  }
  if (props.plan) return map.has(props.plan) ? [map.get(props.plan)!] : []
  if (props.onlyPlan) return map.has(props.onlyPlan) ? [map.get(props.onlyPlan)!] : []
  return [...map.values()]
})

function planStatus(entry: Entry) {
  if ((entry.state?.featureStatuses || []).some((item) => featureStatus(item) === 'FAILED')) return 'FAILED'
  return entry.history?.status || entry.state?.status || 'NOT_RUN'
}

function isOpen(path: string) {
  return openPlans[path] ?? Boolean(props.focusPlan && path === props.focusPlan)
}

function togglePlan(path: string) {
  const next = !isOpen(path)
  openPlans[path] = next
  collapsePlanFeatures(path)
}

function collapsePlanFeatures(planId: string) {
  const prefix = `${planId}:`
  for (const key of Object.keys(openFeatures)) {
    if (key.startsWith(prefix)) delete openFeatures[key]
  }
  for (const key of Object.keys(openScenarios)) {
    if (key.startsWith(prefix)) delete openScenarios[key]
  }
}

function collapseFeatureScenarios(planId: string, featureId: string) {
  const prefix = `${planId}:${featureId}:`
  for (const key of Object.keys(openScenarios)) {
    if (key.startsWith(prefix)) delete openScenarios[key]
  }
}

function isFeatureOpen(planId: string, feature: string) {
  return openFeatures[`${planId}:${feature}`] === true
}

function toggleFeature(planId: string, feature: string) {
  const key = `${planId}:${feature}`
  openFeatures[key] = !isFeatureOpen(planId, feature)
  collapseFeatureScenarios(planId, feature)
}

function isScenarioOpen(planId: string, featureId: string, scenarioIndex: number) {
  return openScenarios[`${planId}:${featureId}:${scenarioIndex}`] === true
}

function toggleScenario(planId: string, featureId: string, scenarioIndex: number) {
  const key = `${planId}:${featureId}:${scenarioIndex}`
  openScenarios[key] = !isScenarioOpen(planId, featureId, scenarioIndex)
}

function ecosystemName(id?: string | null) {
  return (id || '').split('/').pop() || ''
}

function featureName(path: string) {
  const name = featureCatalog.value.find((item) => item.featureId === path)?.name
  if (name && name.trim()) return name.trim()
  return (path.split('/').pop() || path).replace(/\.rfl$/, '')
}

function shorten(text: string, max = 30) {
  return text.length > max ? `${text.slice(0, max - 1)}…` : text
}

function aliasLabel(name: string) {
  return shorten(`$${name}`)
}

function resourceLabel(path: string) {
  const base = path.replace(/\/+$/, '').split('/').filter(Boolean).pop() || path
  return shorten(base)
}

function displayStepText(text: string, featureId: string) {
  let value = text || ''
  const aliases = Object.entries(featureCatalog.value.find((item) => item.featureId === featureId)?.aliases || {})
    .filter(([, raw]) => Boolean(raw))
    .sort((left, right) => right[1].length - left[1].length)
  for (const [name, raw] of aliases) {
    value = value.split(raw).join(aliasLabel(name))
  }
  value = value.replace(/['"]\/(?:tests|ecosystems)\/resources\/[^'"]*['"]/g, (match) => {
    const path = match.slice(1, -1)
    return `'${resourceLabel(path)}'`
  })
  return value.replace(/\s+/g, ' ').trim()
}

function branchLabel(id?: string | null) {
  return branches.value.find((branch) => branch.id === id)?.name || id || branchId.value || 'n/a'
}

function relativePath(id?: string | null) {
  const value = id || ''
  if (!value) return 'n/a'
  const project = props.project
  if (project && value.startsWith(`/${project}/`)) return value.slice(project.length + 1)
  return `/${value.replace(/^\/+/, '')}`
}

function featureFileRoute(featureId: string, resultBranchId?: string | null, line?: number | null) {
  const query: Record<string, string> = {
    featureId,
    projectId: props.project,
    branchId: String(resultBranchId || branchId.value || ''),
  }
  if (line) query.line = String(line)
  return { path: '/feature-edit', query }
}

function ecosystemFileRoute(ecosystemId: string, resultBranchId?: string | null) {
  return {
    path: '/ecosystem-edit',
    query: {
      ecosystemId,
      workspace: props.project,
      projectId: props.project,
      branchId: String(resultBranchId || branchId.value || ''),
    },
  }
}

function resultLine(result: ResultRow | null) {
  if (!result) return null
  if (typeof result.step.line === 'number' && result.step.line > 0) return result.step.line
  const feature = featureCatalog.value.find((item) => item.featureId === result.featureId)
  const scenario = feature?.scenarios?.[result.scenarioIndex]
  if (!scenario || scenario.name !== result.scenarioName) return null
  const steps = result.onFail ? scenario.onFailSteps : scenario.steps
  const step = steps?.[result.stepIndex]
  if (typeof step?.line === 'number' && step.line > 0
      && step.keyword === result.step.keyword && step.text === result.step.text) return step.line
  return null
}

function resultKey(planId: string, featureId: string, scenarioIndex: number, onFail: boolean, stepIndex: number) {
  return `${planId}:${featureId}:${scenarioIndex}:${onFail ? 'on-fail' : 'step'}:${stepIndex}`
}

function openStepResult(planId: string, featureId: string, scenarioIndex: number, onFail: boolean, stepIndex: number) {
  const key = resultKey(planId, featureId, scenarioIndex, onFail, stepIndex)
  selectedResultKey.value = key
  selectedAttachmentUuid.value = ''
  activeTab.value = 'results'
  void nextTick(() => {
    panel.value?.querySelector<HTMLElement>('.plan-run-result-readout')
      ?.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
  })
}

function stepsFor(item: PlanFeatureExecutionResult): StepExecutionResult[] {
  return (item.featureResult?.scenarios || []).flatMap((scenario) => scenario.steps || [])
}

function scenariosFor(item: PlanFeatureExecutionResult): ScenarioExecutionResult[] {
  return item.featureResult?.scenarios || []
}

function scenarioCount(item: PlanFeatureExecutionResult) {
  return scenariosFor(item).length
}

function scenarioStepCount(scenario: ScenarioExecutionResult) {
  return (scenario.steps || []).length
}

function scenarioStatus(scenario: ScenarioExecutionResult) {
  if (scenario.status) return scenario.status
  if ((scenario.steps || []).some((step) => step.status === 'FAILED')) return 'FAILED'
  if ((scenario.steps || []).length && (scenario.steps || []).every((step) => step.status === 'PASSED')) return 'PASSED'
  return 'NOT_RUN'
}


const resultGroups = computed<ResultGroup[]>(() => visibleEntries.value
  .filter((entry) => Boolean(entry.history))
  .map((entry) => {
    const rows: ResultRow[] = []
    for (const item of entry.features) {
      const scenarios = scenariosFor(item)
      for (const [scenarioIndex, scenario] of scenarios.entries()) {
        const addRows = (steps: StepExecutionResult[] | undefined, onFail: boolean) => {
          for (const [stepIndex, step] of (steps || []).entries()) {
            rows.push({
              key: resultKey(entry.planId, item.featureId, scenarioIndex, onFail, stepIndex),
              branchId: entry.history?.branchId || entry.state?.branchId || branchId.value,
              ecosystemId: item.ecosystemId,
              featureId: item.featureId,
              featureName: featureName(item.featureId),
              scenarioIndex,
              scenarioName: scenario.name || 'Scenario',
              stepIndex,
              step,
              onFail,
            })
          }
        }
        addRows(scenario.steps, false)
        addRows(scenario.onFailSteps, true)
      }
    }
    return { entry, rows }
  })
  .filter((group) => group.rows.length > 0))

const selectedResult = computed<ResultRow | null>(() => resultGroups.value
  .flatMap((group) => group.rows)
  .find((row) => row.key === selectedResultKey.value) || null)

const selectedErrorLines = computed<string[]>(() => {
  const step = selectedResult.value?.step
  if (!step) return []
  if (step.errorMessage?.length) return step.errorMessage
  return step.error ? [step.error] : []
})

const selectedStepLine = computed<number | null>(() => resultLine(selectedResult.value))
const selectedStepLocation = computed(() => {
  const result = selectedResult.value
  if (!result || !selectedStepLine.value) return ''
  return `${result.featureId.split('/').filter(Boolean).pop() || 'feature'}:${selectedStepLine.value}`
})

const selectedAttachments = computed<Attachment[]>(() => selectedResult.value?.step.attachments || [])

const selectedAttachment = computed<Attachment | null>(() => selectedAttachments.value
  .find((attachment) => attachment.uuid === selectedAttachmentUuid.value) || selectedAttachments.value[0] || null)

function openAttachment(uuid: string) {
  selectedAttachmentUuid.value = uuid
  activeTab.value = 'attachments'
}

function attachmentLabel(attachment: Attachment) {
  return attachment.type ? `${attachment.name}:${attachment.type}` : attachment.name
}

function attachmentBytes(attachment: Attachment) {
  try {
    const binary = atob(attachment.body || '')
    const bytes = new Uint8Array(binary.length)
    for (let index = 0; index < binary.length; index += 1) bytes[index] = binary.charCodeAt(index)
    return bytes
  } catch {
    return new Uint8Array()
  }
}

function attachmentText(attachment: Attachment) {
  return new TextDecoder().decode(attachmentBytes(attachment))
}

function isImageAttachment(attachment: Attachment) {
  return attachment.type === 'png' || attachment.type === 'jpeg'
}

function attachmentImageUrl(attachment: Attachment) {
  const mime = attachment.type === 'jpeg' ? 'image/jpeg' : 'image/png'
  return `data:${mime};base64,${attachment.body}`
}

function featureStatus(item: PlanFeatureExecutionResult) {
  const steps = stepsFor(item)
  if (steps.some((step) => step.status === 'FAILED')) return 'FAILED'
  if (item.status === 'FAILED') return 'FAILED'
  if (item.status === 'PASSED') return 'PASSED'
  return item.status || 'NOT_RUN'
}

function statusClass(status: string) {
  return status === 'PASSED' ? 'is-passed' : status === 'FAILED' ? 'is-failed' : status === 'RUNNING' ? 'is-running' : 'is-idle'
}

function historyMeta(entry: Entry) {
  if (!entry.history) return 'never run'
  const started = entry.history.startedAt ? new Date(entry.history.startedAt).toLocaleString() : ''
  const duration = entry.history.durationMs != null && entry.history.status !== 'RUNNING' ? ` · ${formatDuration(entry.history.durationMs)}` : ''
  return `${started}${duration}`
}

function formatDuration(ms: number) {
  if (ms < 1000) return `${ms}ms`
  const seconds = ms / 1000
  if (seconds < 60) return `${seconds.toFixed(1)}s`
  return `${Math.floor(seconds / 60)}m ${Math.round(seconds % 60)}s`
}

function durationText(ms?: number | null) {
  return ms && ms > 0 ? formatDuration(ms) : ''
}

function clampHeight(value: number) {
  return Math.max(130, Math.min(Math.max(220, window.innerHeight - 100), Math.round(value)))
}

function setPanelHeight(value: number) {
  panelHeight.value = clampHeight(value)
}

function persistPanelHeight() {
  void updateLayout({ planPanelHeight: panelHeight.value })
}

function applyPanelHeight(value: number) {
  setPanelHeight(value)
  persistPanelHeight()
}

function startHeightResize(event: PointerEvent) {
  event.preventDefault()
  const startY = event.clientY
  const startHeight = panelHeight.value
  const move = (next: PointerEvent) => setPanelHeight(startHeight + startY - next.clientY)
  const finish = () => {
    window.removeEventListener('pointermove', move)
    window.removeEventListener('pointerup', finish)
    window.removeEventListener('pointercancel', finish)
    document.body.classList.remove('is-resizing')
    persistPanelHeight()
  }
  document.body.classList.add('is-resizing')
  window.addEventListener('pointermove', move)
  window.addEventListener('pointerup', finish)
  window.addEventListener('pointercancel', finish)
}

function resizeHeightKey(event: KeyboardEvent) {
  if (event.key !== 'ArrowUp' && event.key !== 'ArrowDown') return
  event.preventDefault()
  applyPanelHeight(panelHeight.value + (event.key === 'ArrowUp' ? 16 : -16))
}

function stop() {
  if (timer) clearTimeout(timer)
  timer = null
}

async function loadPlans() {
  if (!props.project) return
  if (!branchId.value) return
  try {
    const [planList, featureList] = await Promise.all([
      getPlans(branchId.value),
      getFeatures(branchId.value).catch(() => [] as Feature[]),
    ])
    plans.value = planList
    featureCatalog.value = featureList
  } catch (cause) { error.value = cause instanceof Error ? cause.message : String(cause) }
}

async function refresh() {
  stop()
  if (!props.project) return
  try {
    if (!branchId.value) return
    histories.value = await getPlanHistories(props.project, branchId.value)
    error.value = ''
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
  }
  if (alive) timer = setTimeout(refresh, 1000)
}

watch(() => [props.project, branchId.value], () => { void loadPlans(); void refresh() })
watch(() => props.context, () => { for (const key of Object.keys(openPlans)) delete openPlans[key]; if (props.focusPlan) { openPlans[props.focusPlan] = true; collapsePlanFeatures(props.focusPlan) } void loadPlans(); void refresh() })
watch(() => props.reveal, () => { if (props.reveal > 0) { panelOpen.value = true; if (props.focusPlan) { openPlans[props.focusPlan] = true; collapsePlanFeatures(props.focusPlan) } void refresh() } }, { immediate: true })
onMounted(async () => { await loadLayout(); setPanelHeight(layout.value.planPanelHeight); if (props.focusPlan) { openPlans[props.focusPlan] = true; collapsePlanFeatures(props.focusPlan) } void loadPlans(); void refresh() })
onBeforeUnmount(() => { alive = false; stop() })
</script>
