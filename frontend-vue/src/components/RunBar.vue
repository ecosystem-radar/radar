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
  <section class="run-bar">
    <div class="run-bar-head"><span class="eyebrow run-bar-title">DEV TOOLS</span><span v-if="profile?.lastRunAt" class="run-bar-last">{{ lastRun }}</span></div>
    <div class="run-bar-fields">
      <label v-if="mode === 'feature'" class="run-bar-field run-bar-feature-field">
        <span>Feature</span>
        <div class="run-bar-readonly" :title="featureName">{{ featureName }}</div>
      </label>
      <label v-if="mode === 'feature'" class="run-bar-field run-bar-ecosystem-field">
        <span>Ecosystem</span>
        <select v-model="ecosystem" :disabled="busy || !ecosystems.length">
          <option v-if="!ecosystems.length" value="">Loading ecosystems…</option>
          <option v-for="item in ecosystems" :key="item.name" :value="item.name">{{ item.name }}</option>
        </select>
      </label>
      <label v-else class="run-bar-field run-bar-plan">
        <span>Plan</span>
        <select v-model="plan" :disabled="busy || !plans.length">
          <option v-if="!plans.length" value="">No existing plans</option>
          <option v-for="item in plans" :key="item.path || item.plan" :value="item.path || item.plan">{{ item.displayName || item.name || item.path || item.plan }}</option>
        </select>
      </label>
      <button class="btn run-bar-run" type="button" :disabled="busy || !canRun" title="Run" aria-label="Run" @click="run">
        <AppIcon name="play" :size="14" />
      </button>
    </div>
    <div v-if="error" class="run-bar-error">{{ error }}</div>
    <PlanRunMenu v-if="showPanel && showPlanPanel" :project="project || ''" :reveal="panelReveal" :focus-plan="panelFocus" />
  </section>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'
import PlanRunMenu from './PlanRunMenu.vue'
import {
  ensureFeatureRunProfile, ensurePlanRunProfile, finishRunProfile, getEcosystems,
  getFeatureRunProfile, getPlanRun, getPlanRunProfile, getPlans, startRunProfile,
} from '../api/catalog'
import type { EcosystemSummary, PlanSummary, RunProfile } from '../api/types'


const props = withDefaults(defineProps<{ mode: 'feature' | 'plan'; feature?: string; project?: string; initialPlan?: string; showPanel?: boolean }>(), { showPanel: true })
const emit = defineEmits<{ started: [planPath: string] }>()
const ecosystems = ref<EcosystemSummary[]>([])
const plans = ref<PlanSummary[]>([])
const ecosystem = ref('')
const plan = ref('')
const profile = ref<RunProfile | null>(null)
const busy = ref(false)
const error = ref('')
const showPlanPanel = ref(false)
const panelReveal = ref(0)
const panelFocus = ref('')
let stopped = false
let runId = ''

const featureName = computed(() => (props.feature || '').split('/').pop() || 'Feature')
const canRun = computed(() => Boolean(props.mode === 'feature' ? ecosystem.value : plan.value))
const lastRun = computed(() => {
  if (!profile.value?.lastRunAt) return ''
  const date = new Date(profile.value.lastRunAt).toLocaleString()
  return profile.value.lastRunSuccess == null ? `Last run ${date}` : `Last run ${date} · ${profile.value.lastRunSuccess ? 'passed' : 'failed'}`
})

async function load() {
  try {
    const [allPlans, allEcosystems] = await Promise.all([getPlans(), getEcosystems()])
    plans.value = allPlans.filter((item) => item.path || item.plan)
    ecosystems.value = allEcosystems.filter((item) => !props.project || item.projectId === props.project)
    if (!ecosystems.value.length) ecosystems.value = allEcosystems
    if (props.mode === 'feature') await loadFeature()
    else await loadPlan()
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
  }
}

function relativeFeature() {
  const parts = (props.feature || '').split('/')
  return parts.length > 1 ? parts.slice(1).join('/') : (props.feature || '')
}

async function loadFeature() {
  try {
    profile.value = await getFeatureRunProfile(props.feature || '')
    ecosystem.value = profile.value.ecosystem || ''
  } catch { /* no profile yet */ }
  if (!ecosystem.value) {
    const match = plans.value.find((item) => (item.features || []).some((feature) => feature.feature === relativeFeature()))
    ecosystem.value = match?.features?.find((feature) => feature.feature === relativeFeature())?.ecosystem || ecosystems.value[0]?.name || ''
  }
}

async function loadPlan() {
  const preferred = props.initialPlan || plans.value.find((item) => !props.project || item.projectId === props.project || item.path?.startsWith(`${props.project}/`))?.path || plans.value[0]?.path || ''
  plan.value = preferred
  if (!preferred) return
  try { profile.value = await getPlanRunProfile(preferred) } catch { /* no profile yet */ }
}

async function run() {
  if (!canRun.value || busy.value) return
  busy.value = true
  error.value = ''
  stopped = false
  try {
    const ensured = props.mode === 'feature'
      ? await ensureFeatureRunProfile(props.feature || '', ecosystem.value)
      : await ensurePlanRunProfile(plan.value)
    profile.value = ensured
    const started = await startRunProfile(ensured.id)
    profile.value = started.profile
    runId = started.runId
    panelFocus.value = ensured.planPath
    panelReveal.value += 1
    showPlanPanel.value = true
    emit('started', ensured.planPath)
    await poll(ensured.id)
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
  } finally {
    busy.value = false
  }
}

async function poll(profileId: string) {
  for (let attempt = 0; attempt < 240 && !stopped; attempt += 1) {
    await new Promise((resolve) => setTimeout(resolve, 1500))
    const state = await getPlanRun(runId)
    if (state.status !== 'RUNNING') {
      profile.value = await finishRunProfile(profileId, state.status === 'PASSED')
      return
    }
  }
}

onMounted(load)
watch(() => [props.mode, props.feature, props.project, props.initialPlan], () => { profile.value = null; error.value = ''; void load() })
onBeforeUnmount(() => { stopped = true })
</script>
