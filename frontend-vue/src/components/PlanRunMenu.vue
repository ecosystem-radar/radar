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
  <aside v-if="state" class="plan-run-panel">
    <header class="plan-run-panel-head">
      <div class="plan-run-panel-title"><span class="eyebrow">PLAN RUN</span><strong>{{ state.name || 'Plan' }}</strong></div>
      <div class="plan-run-panel-actions">
        <span class="plan-run-panel-status" :class="statusClass(planStatus)">{{ planStatus }}</span>
        <button class="icon-button" type="button" title="Close" aria-label="Close plan status" @click="$emit('close')"><AppIcon name="x" :size="13" /></button>
      </div>
    </header>
    <div class="plan-run-tree">
      <div class="plan-run-node">
        <button class="plan-run-row plan-run-plan-row" type="button" :aria-expanded="planOpen" @click="planOpen = !planOpen">
          <AppIcon name="chevron" :size="11" class="plan-run-chevron" :class="{ 'is-open': planOpen }" />
          <span class="plan-run-status" :class="statusClass(planStatus)"><AppIcon v-if="planStatus === 'PASSED'" name="check" :size="11" /><AppIcon v-else-if="planStatus === 'FAILED'" name="x" :size="11" /><span v-else-if="planStatus === 'RUNNING'" class="plan-run-spinner"></span><span v-else class="plan-run-dot"></span></span>
          <AppIcon name="plan" :size="14" />
          <span class="plan-run-name">{{ state.name || 'Plan' }}</span>
          <span class="plan-run-count">{{ state.completedFeatures ?? 0 }}/{{ state.totalFeatures ?? features.length }}</span>
        </button>
        <div v-if="planOpen" class="plan-run-children">
          <div v-for="(item, index) in features" :key="item.feature" class="plan-run-node">
            <button class="plan-run-row" type="button" :aria-expanded="isOpen(item.feature)" @click="toggle(item.feature)">
              <AppIcon name="chevron" :size="11" class="plan-run-chevron" :class="{ 'is-open': isOpen(item.feature) }" />
              <span class="plan-run-status" :class="statusClass(featureStatus(item))"><AppIcon v-if="featureStatus(item) === 'PASSED'" name="check" :size="11" /><AppIcon v-else-if="featureStatus(item) === 'FAILED'" name="x" :size="11" /><span v-else-if="featureStatus(item) === 'RUNNING'" class="plan-run-spinner"></span><span v-else class="plan-run-dot"></span></span>
              <AppIcon name="feature" :size="13" />
              <span class="plan-run-name">{{ featureName(item.feature) }}</span>
              <span v-if="item.ecosystem" class="plan-run-count">{{ item.ecosystem }}</span>
            </button>
            <div v-if="isOpen(item.feature)" class="plan-run-children">
              <div v-if="featureStatus(item) === 'RUNNING'" class="plan-run-note">Running…</div>
              <div v-else-if="!stepsFor(item).length" class="plan-run-note">{{ featureStatus(item) === 'NOT_RUN' ? 'Waiting…' : 'No steps' }}</div>
              <div v-for="(step, stepIndex) in stepsFor(item)" :key="`${item.feature}-${index}-${stepIndex}`" class="plan-run-row plan-run-step">
                <span class="plan-run-step-space"></span>
                <span class="plan-run-status" :class="statusClass(step.status)"><AppIcon v-if="step.status === 'PASSED'" name="check" :size="10" /><AppIcon v-else-if="step.status === 'FAILED'" name="x" :size="10" /><span v-else class="plan-run-dot"></span></span>
                <span class="plan-run-step-text"><b>{{ step.keyword }}</b> {{ step.text }}</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </aside>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'
import { getPlanRun } from '../api/catalog'
import type { PlanFeatureResult, PlanRunState, StepResult } from '../api/types'

const props = defineProps<{ runId: string }>()
defineEmits<{ close: [] }>()
const state = ref<PlanRunState | null>(null)
const planOpen = ref(true)
const openFeatures = reactive<Record<string, boolean>>({})
let timer: ReturnType<typeof setTimeout> | null = null
let alive = true

const features = computed<PlanFeatureResult[]>(() => state.value?.featureStatuses || state.value?.features || [])

function isOpen(feature: string) {
  return openFeatures[feature] !== false
}

function toggle(feature: string) {
  openFeatures[feature] = !isOpen(feature)
}

function featureName(path: string) {
  return path.split('/').pop() || path
}

function stepsFor(item: PlanFeatureResult): StepResult[] {
  return (item.featureResult?.scenarios || []).flatMap((scenario) => scenario.steps || [])
}

function featureStatus(item: PlanFeatureResult) {
  const steps = stepsFor(item)
  if (steps.some((step) => step.status === 'FAILED')) return 'FAILED'
  if (item.status === 'FAILED') return 'FAILED'
  if (item.status === 'PASSED') return 'PASSED'
  return item.status || 'NOT_RUN'
}

const planStatus = computed(() => {
  if (features.value.some((item) => featureStatus(item) === 'FAILED')) return 'FAILED'
  return state.value?.status || 'RUNNING'
})

function statusClass(status: string) {
  return status === 'PASSED' ? 'is-passed' : status === 'FAILED' ? 'is-failed' : status === 'RUNNING' ? 'is-running' : 'is-idle'
}

function stop() {
  if (timer) clearTimeout(timer)
  timer = null
}

async function refresh() {
  stop()
  try {
    state.value = await getPlanRun(props.runId)
    for (const item of features.value) {
      if (!(item.feature in openFeatures)) openFeatures[item.feature] = true
    }
    if (alive && state.value.status === 'RUNNING') timer = setTimeout(refresh, 1000)
  } catch (error) {
    if (alive) {
      state.value = { id: props.runId, status: 'FAILED', error: error instanceof Error ? error.message : String(error) }
    }
  }
}

watch(() => props.runId, () => { state.value = null; void refresh() }, { immediate: true })
onMounted(() => { alive = true })
onBeforeUnmount(() => { alive = false; stop() })
</script>
