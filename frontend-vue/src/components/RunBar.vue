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
  <section class="run-bar" :class="{ 'is-floating': !pinned }">
    <div class="run-bar-fields">
      <label v-if="mode === 'feature'" class="run-bar-field run-bar-feature-field">
        <span>Feature</span>
        <div class="run-bar-readonly" :title="featureName">{{ featureName }}</div>
      </label>
      <label v-if="mode === 'feature'" class="run-bar-field run-bar-ecosystem-field">
        <span>Ecosystem</span>
        <select v-model="ecosystem" :disabled="busy || !ecosystems.length">
          <option v-if="!ecosystems.length" value="">Loading ecosystems…</option>
          <option v-for="item in ecosystems" :key="item.ecosystemId" :value="item.ecosystemId">{{ item.name }}</option>
        </select>
      </label>
      <label v-else class="run-bar-field run-bar-plan">
        <span>Plan</span>
        <select v-model="plan" :disabled="busy || !plans.length">
          <option v-if="!plans.length" value="">No existing plans</option>
          <option v-for="item in plans" :key="item.planId" :value="item.planId">{{ item.displayName || item.name || item.planId }}</option>
        </select>
      </label>
      <button class="btn run-bar-run" type="button" :disabled="busy || !canRun" title="Run" aria-label="Run" @click="run">
        <AppIcon name="play" :size="14" />
      </button>
      <span v-if="props.project" class="run-bar-separator" aria-hidden="true"></span>
      <label v-if="props.project" class="run-bar-field run-bar-branch">
        <span>Branch</span>
        <select :value="branchId" :disabled="busy || !branches.length" @change="selectBranch(($event.target as HTMLSelectElement).value)">
          <option v-if="!branches.length" value="">Loading branches…</option>
          <option v-for="item in branches" :key="item.id" :value="item.id">{{ item.name }}</option>
        </select>
      </label>
      <button v-if="props.project && integrationType === 'local'" class="btn run-bar-branch-action" type="button" title="New branch" aria-label="New branch" :disabled="busy" @click="newBranch"><AppIcon name="plus" :size="12" /></button>
      <button v-if="branchId && !isMain && integrationType === 'local'" class="btn run-bar-branch-action" type="button" title="Merge into main" :disabled="busy" @click="mergeCurrent">Merge</button>
      <button v-if="branchId && !isMain" class="btn run-bar-branch-action" type="button" title="Delete branch" :disabled="busy" @click="removeBranch"><AppIcon name="x" :size="12" /></button>
      <button class="run-bar-toggle" :class="{ 'is-pinned': pinned }" type="button" :title="pinned ? 'Unpin' : 'Pin'" :aria-label="pinned ? 'Unpin dev tools' : 'Pin dev tools'" @click="pinned = !pinned"><AppIcon name="pin" :size="12" /></button>
    </div>
    <div v-if="error" class="run-bar-error">{{ error }}</div>
  </section>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'
import { getEcosystems, getPlanHistory, getPlans, getProjects, startFeature, startPlan, createBranch, deleteBranch, mergeBranch } from '../api/catalog'
import type { EcosystemSummary, Plan } from '../api/types'
import { useProjectBranch } from '../composables/useProjectBranch'
import { showPlanPanel } from '../ui/planPanel'


const props = withDefaults(defineProps<{ mode: 'feature' | 'plan'; featureId?: string; project?: string; initialPlan?: string }>(), {})
const ecosystems = ref<EcosystemSummary[]>([])
const plans = ref<Plan[]>([])
const ecosystem = ref('')
const plan = ref('')
const busy = ref(false)
const error = ref('')
const pinned = ref(false)
const integrationType = ref('local')
const projectRef = computed(() => props.project || '')
const { branches, branchId, isMain, load: reloadBranches, select } = useProjectBranch(projectRef)
let stopped = false
let runId = ''

const featureName = computed(() => (props.featureId || '').split('/').pop() || 'Feature')
const canRun = computed(() => Boolean(branchId.value && (props.mode === 'feature' ? ecosystem.value : plan.value)))

async function load() {
  if (!branchId.value) return
  try {
    const [allPlans, allEcosystems, allProjects] = await Promise.all([getPlans(branchId.value), getEcosystems(branchId.value), getProjects()])
    integrationType.value = allProjects.find((item) => item.id === props.project)?.integrationType || 'local'
    plans.value = allPlans.filter((item) => item.planId)
    ecosystems.value = allEcosystems.filter((item) => !props.project || item.ecosystemId?.startsWith(`/${props.project}/`))
    if (!ecosystems.value.length) ecosystems.value = allEcosystems
    if (props.mode === 'feature') await loadFeature()
    else await loadPlan()
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
  }
}

function relativeFeature() {
  const parts = (props.featureId || '').split('/')
  return parts.length > 1 ? parts.slice(1).join('/') : (props.featureId || '')
}

async function loadFeature() {
  const match = plans.value.find((item) => (item.features || []).some((feature) => feature.featureId === props.featureId))
  ecosystem.value = match?.features?.find((feature) => feature.featureId === props.featureId)?.ecosystemId || ecosystems.value[0]?.ecosystemId || ''
}

async function loadPlan() {
  const preferred = props.initialPlan || plans.value.find((item) => !props.project || item.planId?.startsWith(`/${props.project}/`))?.planId || plans.value[0]?.planId || ''
  plan.value = preferred
}

async function run() {
  if (!canRun.value || busy.value) return
  busy.value = true
  error.value = ''
  stopped = false
  try {
    const started = props.mode === 'feature'
      ? await startFeature(props.featureId || '', ecosystem.value, branchId.value)
      : await startPlan(plan.value, branchId.value)
    runId = started.id
    showPlanPanel({ project: props.project || '', onlyPlan: started.planId, includeTemporary: props.mode === 'feature', focusPlan: started.planId, open: true, unfold: true })
    await poll()
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
  } finally {
    busy.value = false
  }
}

async function selectBranch(id: string) {
  await select(id)
  await load()
}

async function newBranch() {
  const name = window.prompt('New branch name', '')
  if (!name || !name.trim()) return
  const main = window.confirm('Create this branch as a main branch? Main branches are read-only and change only by merging into them.')
  try {
    const created = await createBranch(props.project || '', name.trim(), main)
    await reloadBranches()
    await select(created.id)
    await load()
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
  }
}

async function mergeCurrent() {
  if (!branchId.value || isMain.value) return
  const mains = branches.value.filter((item) => item.main)
  if (!mains.length) return
  let target = mains[0]
  if (mains.length > 1) {
    const answer = window.prompt(`Merge into which main branch? ${mains.map((item) => item.name).join(', ')}`, target.name)
    if (!answer) return
    const selected = mains.find((item) => item.name === answer.trim())
    if (!selected) { error.value = 'Main branch not found'; return }
    target = selected
  }
  if (!window.confirm(`Merge this branch into ${target.name} and delete the branch?`)) return
  try {
    await mergeBranch(props.project || '', branchId.value, target.id)
    await reloadBranches()
    await select(target.id)
    await load()
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
  }
}

async function removeBranch() {
  if (!branchId.value || isMain.value) return
  if (!window.confirm('Delete this branch and its plan run history? For GitLab projects the remote branch is deleted too.')) return
  try {
    await deleteBranch(props.project || '', branchId.value)
    await reloadBranches()
    const main = branches.value.find((item) => item.main)
    if (main) await select(main.id)
    await load()
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
  }
}

async function poll() {
  for (let attempt = 0; attempt < 240 && !stopped; attempt += 1) {
    await new Promise((resolve) => setTimeout(resolve, 1500))
    const state = await getPlanHistory(runId)
    if (!['QUEUED', 'RUNNING', 'STOPPING'].includes(state.status)) return
  }
}

onMounted(load)
watch(() => [props.mode, props.featureId, props.project, props.initialPlan, branchId.value], () => { error.value = ''; pinned.value = false; if (branchId.value) void load() })
onBeforeUnmount(() => { stopped = true })
</script>
