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
  <aside v-if="embedded || entries.length" class="plan-run-panel" :class="{ 'is-collapsed': !embedded && !panelOpen, 'is-embedded': embedded }" :style="embedded ? undefined : { '--plan-run-height': `${panelHeight}px` }">
    <div v-if="!embedded && panelOpen" class="plan-run-resizer" role="separator" tabindex="0" aria-orientation="horizontal" aria-label="Resize plan history" @pointerdown="startHeightResize" @keydown="resizeHeightKey"></div>
    <header v-if="!embedded" class="plan-run-panel-head">
      <div class="plan-run-panel-title">
        <template v-if="runningEntries.length === 1"><span class="plan-run-spinner"></span><strong>{{ runningEntries[0].planName }}</strong></template>
        <strong v-else-if="runningEntries.length > 1">Running plans: {{ runningEntries.length }}</strong>
      </div>
      <div class="plan-run-panel-actions">
        <button class="icon-button plan-run-panel-toggle" type="button" :title="panelOpen ? 'Collapse' : 'Expand'" :aria-label="panelOpen ? 'Collapse plan history' : 'Expand plan history'" :aria-expanded="panelOpen" @click="togglePanel"><AppIcon name="chevron" :size="12" class="plan-run-chevron" :class="{ 'is-open': panelOpen }" /></button>
      </div>
    </header>
    <header v-else class="plan-run-panel-head plan-run-embedded-head">
      <div class="plan-run-panel-title">
        <AppIcon name="play" :size="12" />
        <strong>Runs</strong>
      </div>
      <span v-if="runningEntries.length" class="plan-run-embedded-status">
        <span class="plan-run-spinner"></span>{{ runningEntries.length }} running
      </span>
      <span v-else class="plan-run-embedded-status is-idle">No running plans</span>
    </header>
    <div v-if="embedded || panelOpen" class="plan-run-tree">
      <div v-if="embedded && !visibleEntries.length" class="plan-run-note">No plan runs yet.</div>
      <div v-for="entry in visibleEntries" :key="entry.planId" class="plan-run-node">
        <button class="plan-run-row plan-run-plan-row" :class="{ 'is-running-plan': isRunningEntry(entry) }" type="button" :aria-expanded="isOpen(entry.planId)" @click="togglePlan(entry.planId)">
          <AppIcon name="chevron" :size="11" class="plan-run-chevron" :class="{ 'is-open': isOpen(entry.planId) }" />
          <span class="plan-run-status" :class="statusClass(planStatus(entry))"><AppIcon v-if="planStatus(entry) === 'PASSED'" name="check" :size="11" /><AppIcon v-else-if="planStatus(entry) === 'FAILED'" name="x" :size="11" /><span v-else-if="planStatus(entry) === 'RUNNING'" class="plan-run-spinner"></span><span v-else class="plan-run-dot"></span></span>
          <AppIcon name="plan" :size="14" />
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
                <AppIcon name="feature" :size="13" />
                <span class="plan-run-name">{{ featureName(item.featureId) }}</span>
                <span class="plan-run-feature-meta">
                  <span v-if="item.ecosystemId" class="plan-run-count">{{ item.ecosystemId }}</span>
                  <span class="plan-run-time">{{ durationText(item.durationMs) }}</span>
                </span>
              </button>
              <div v-if="isFeatureOpen(entry.planId, item.featureId)" class="plan-run-children">
                <div v-if="featureStatus(item) === 'RUNNING'" class="plan-run-note">Running…</div>
                <div v-else-if="!stepsFor(item).length" class="plan-run-note">{{ featureStatus(item) === 'NOT_RUN' ? 'Waiting…' : 'No steps' }}</div>
                <RouterLink v-for="(step, stepIndex) in stepsFor(item)" :key="`${entry.planId}-${index}-${stepIndex}`" class="plan-run-row plan-run-step" :to="featureLink(entry, item)" title="Open feature in editor">
                  <span class="plan-run-step-space"></span>
                  <span class="plan-run-status" :class="statusClass(step.status)"><AppIcon v-if="step.status === 'PASSED'" name="check" :size="10" /><AppIcon v-else-if="step.status === 'FAILED'" name="x" :size="10" /><span v-else class="plan-run-dot"></span></span>
                  <span class="plan-run-step-text"><b>{{ step.keyword }}</b> {{ step.text }}</span>
                  <span class="plan-run-time">{{ durationText(step.durationMs) }}</span>
                </RouterLink>
                <template v-if="onFailStepsFor(item).length">
                  <div class="plan-run-note" title="Diagnostics that ran after the scenario failed">On fail diagnostics</div>
                  <RouterLink v-for="(step, stepIndex) in onFailStepsFor(item)" :key="`${entry.planId}-${index}-on-fail-${stepIndex}`" class="plan-run-row plan-run-step" :to="featureLink(entry, item)" title="Open feature in editor">
                    <span class="plan-run-step-space"></span>
                    <span class="plan-run-status" :class="statusClass(step.status)"><AppIcon v-if="step.status === 'PASSED'" name="check" :size="10" /><AppIcon v-else-if="step.status === 'FAILED'" name="x" :size="10" /><span v-else class="plan-run-dot"></span></span>
                    <span class="plan-run-step-text"><b>{{ step.keyword }}</b> {{ step.text }}</span>
                    <span class="plan-run-time">{{ durationText(step.durationMs) }}</span>
                  </RouterLink>
                </template>
              </div>
            </div>
          </template>
        </div>
      </div>
    </div>
  </aside>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'
import { getPlanHistories, getPlans } from '../api/catalog'
import type { PlanExecutionHistory, PlanFeatureExecutionResult, PlanRunState, Plan, StepExecutionResult } from '../api/types'
import { useProjectBranch } from '../composables/useProjectBranch'
import { useLayoutSettings } from '../composables/useLayoutSettings'

const props = withDefaults(defineProps<{ project: string; plan?: string; onlyPlan?: string; onlyPlanName?: string; includeTemporary?: boolean; reveal?: number; focusPlan?: string; open?: boolean; context?: number; embedded?: boolean }>(), { includeTemporary: false, reveal: 0, open: false, embedded: false })
const emit = defineEmits<{ 'update:open': [value: boolean] }>()
const projectRef = computed(() => props.project || '')
const { branchId } = useProjectBranch(projectRef)
const { layout, load: loadLayout, update: updateLayout } = useLayoutSettings()
interface Entry {
  planId: string
  planName: string
  history: PlanExecutionHistory | null
  state: PlanRunState | null
  features: PlanFeatureExecutionResult[]
}
const plans = ref<Plan[]>([])
const histories = ref<PlanExecutionHistory[]>([])
const error = ref('')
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
  openPlans[path] = !isOpen(path)
}

function isFeatureOpen(planId: string, feature: string) {
  return openFeatures[`${planId}:${feature}`] !== false
}

function toggleFeature(planId: string, feature: string) {
  const key = `${planId}:${feature}`
  openFeatures[key] = !isFeatureOpen(planId, feature)
}

function ecosystemName(id?: string | null) {
  return (id || '').split('/').pop() || ''
}

function featureName(path: string) {
  return path.split('/').pop() || path
}

function featureLink(entry: Entry, item: PlanFeatureExecutionResult) {
  const project = entry.planId.split('/').filter(Boolean)[0] || props.project
  const feature = item.featureId.startsWith(`/${project}/`) ? item.featureId : `/${project}/${item.featureId}`
  return { path: '/feature-edit', query: { featureId: feature, projectId: project, branchId: branchId.value, from: 'plan' } }
}

function stepsFor(item: PlanFeatureExecutionResult): StepExecutionResult[] {
  return (item.featureResult?.scenarios || []).flatMap((scenario) => scenario.steps || [])
}

function onFailStepsFor(item: PlanFeatureExecutionResult): StepExecutionResult[] {
  return (item.featureResult?.scenarios || []).flatMap((scenario) => scenario.onFailSteps || [])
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
  try { plans.value = await getPlans(branchId.value) }
  catch (cause) { error.value = cause instanceof Error ? cause.message : String(cause) }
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
watch(() => props.context, () => { for (const key of Object.keys(openPlans)) delete openPlans[key]; if (props.focusPlan) openPlans[props.focusPlan] = true; void loadPlans(); void refresh() })
watch(() => props.reveal, () => { if (props.reveal > 0) { panelOpen.value = true; if (props.focusPlan) openPlans[props.focusPlan] = true; void refresh() } }, { immediate: true })
onMounted(async () => { await loadLayout(); setPanelHeight(layout.value.planPanelHeight); if (props.focusPlan) openPlans[props.focusPlan] = true; void loadPlans(); void refresh() })
onBeforeUnmount(() => { alive = false; stop() })
</script>
