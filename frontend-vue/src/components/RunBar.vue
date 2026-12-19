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
  <section class="run-bar" :class="{ 'is-floating': !pinned, 'has-notice': Boolean(mergeNotice) }">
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
      <div v-if="props.project" class="run-bar-field run-bar-branch">
        <span>Branch</span>
        <div ref="branchPicker" class="branch-picker">
          <button class="branch-trigger" type="button" :disabled="busy || merging || !branches.length" :aria-expanded="branchMenuOpen" aria-haspopup="menu" @click="toggleBranchMenu">
            <span class="branch-name">{{ currentBranch?.name || 'Loading branches…' }}</span>
            <span v-if="merging" class="branch-spinner" aria-hidden="true"></span>
            <AppIcon name="chevron" :size="11" class="branch-chevron" :class="{ 'is-open': branchMenuOpen }" />
          </button>
          <div v-if="branchMenuOpen" class="branch-menu" role="menu">
            <div class="branch-menu-list">
              <div v-for="branch in branches" :key="branch.id" class="branch-menu-row" :class="{ 'is-current': branch.id === branchId }">
                <button class="branch-menu-branch" type="button" role="menuitem" @click="chooseBranch(branch)">
                  <AppIcon v-if="branch.id === branchId" name="chevron" :size="11" class="branch-menu-arrow" />
                  <span v-else class="branch-menu-arrow-spacer" aria-hidden="true"></span>
                  <span class="branch-menu-name">{{ branch.name }}</span>
                </button>
                <button v-if="!branch.main" class="branch-menu-merge" type="button" :disabled="busy || merging" @click.stop="requestMerge(branch)"><AppIcon name="check" :size="10" class="branch-menu-merge-icon" /><span>merge</span></button>
                <button v-if="!branch.main" class="branch-menu-delete" type="button" title="Delete branch" aria-label="Delete branch" :disabled="busy || merging" @click.stop="askDeleteBranch(branch)"><AppIcon name="x" :size="10" /></button>
              </div>
            </div>
            <div class="branch-menu-separator"></div>
            <button class="branch-menu-create" type="button" :disabled="busy || merging" @click="openNewBranch"><AppIcon name="plus" :size="11" /><span>create new branch</span></button>
          </div>
          <div v-if="mergeNotice" class="branch-notice" role="status">
            <span>{{ mergeNotice }}</span>
            <button class="branch-notice-ok" type="button" @click="mergeNotice = ''">ok</button>
          </div>
        </div>
      </div>
    </div>
    <button class="run-bar-toggle" :class="{ 'is-pinned': pinned }" type="button" :title="pinned ? 'Unpin' : 'Pin'" :aria-label="pinned ? 'Unpin dev tools' : 'Pin dev tools'" @click="togglePin"><AppIcon name="pin" :size="12" /></button>
    <div v-if="error" class="run-bar-error">{{ error }}</div>
  </section>

  <dialog ref="newBranchDialog" class="create-dialog add-project-dialog">
    <form class="create-dialog-body" @submit.prevent="submitNewBranch">
      <div class="create-dialog-head"><div><div class="eyebrow">branch</div><h2>create new branch</h2></div><button class="icon-button" type="button" @click="newBranchDialog?.close()"><AppIcon name="x" /></button></div>
      <div class="create-field"><label>branch name</label><input v-model="newBranchName" autocomplete="off" autofocus></div>
      <p class="add-local-copy">Main branches are read-only and change only by merging into them.</p>
      <div v-if="newBranchError" class="page-error">{{ newBranchError }}</div>
      <div class="create-actions"><button class="btn btn-ghost" type="button" @click="newBranchDialog?.close()">cancel</button><button class="btn btn-primary" type="submit" :disabled="newBranchBusy">{{ newBranchBusy ? 'creating…' : 'create' }}</button></div>
    </form>
  </dialog>

  <dialog ref="mergeDialog" class="create-dialog add-project-dialog">
    <form class="create-dialog-body" @submit.prevent="submitMergeTarget">
      <div class="create-dialog-head"><div><div class="eyebrow">branch</div><h2>merge branch</h2></div><button class="icon-button" type="button" @click="mergeDialog?.close()"><AppIcon name="x" /></button></div>
      <p class="add-local-copy">Merge <code>{{ pendingMergeSource?.name }}</code> into a main branch.</p>
      <div class="create-field"><label>target main branch</label><select v-model="mergeTargetId"><option v-for="item in mergeTargets" :key="item.id" :value="item.id">{{ item.name }}</option></select></div>
      <p class="add-local-copy">{{ integrationType === 'gitlab' ? 'A merge request will be created in GitLab.' : 'The branch will be merged and removed.' }}</p>
      <div class="create-actions"><button class="btn btn-ghost" type="button" @click="mergeDialog?.close()">cancel</button><button class="btn btn-primary" type="submit" :disabled="!mergeTargetId">merge</button></div>
    </form>
  </dialog>

  <dialog ref="deleteBranchDialog" class="create-dialog confirm-dialog">
    <div class="create-dialog-body">
      <div class="create-dialog-head"><div><div class="eyebrow">branch</div><h2>delete branch?</h2></div><button class="icon-button" type="button" @click="deleteBranchDialog?.close()"><AppIcon name="x" /></button></div>
      <p class="confirm-copy">Delete <code>{{ pendingDeleteBranch?.name }}</code> and its plan run history? For GitLab projects the remote branch is deleted too.</p>
      <div v-if="deleteBranchError" class="page-error">{{ deleteBranchError }}</div>
      <div class="create-actions"><button class="btn btn-ghost" type="button" @click="deleteBranchDialog?.close()">cancel</button><button class="btn btn-danger" type="button" :disabled="deleteBranchBusy" @click="submitDeleteBranch">{{ deleteBranchBusy ? 'deleting…' : 'delete' }}</button></div>
    </div>
  </dialog>
</template>
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'
import { getEcosystems, getPlanHistory, getPlans, getProjects, startFeature, startPlan, createBranch, deleteBranch, mergeBranch } from '../api/catalog'
import type { EcosystemSummary, Plan, ProjectBranch } from '../api/types'
import { useProjectBranch } from '../composables/useProjectBranch'
import { useLayoutSettings } from '../composables/useLayoutSettings'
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
const branchMenuOpen = ref(false)
const branchPicker = ref<HTMLElement | null>(null)
const merging = ref(false)
const mergeNotice = ref('')
const newBranchDialog = ref<HTMLDialogElement | null>(null)
const newBranchName = ref('')
const newBranchError = ref('')
const newBranchBusy = ref(false)
const mergeDialog = ref<HTMLDialogElement | null>(null)
const mergeTargets = ref<ProjectBranch[]>([])
const mergeTargetId = ref('')
const pendingMergeSource = ref<ProjectBranch | null>(null)
const deleteBranchDialog = ref<HTMLDialogElement | null>(null)
const pendingDeleteBranch = ref<ProjectBranch | null>(null)
const deleteBranchError = ref('')
const deleteBranchBusy = ref(false)
const projectRef = computed(() => props.project || '')
const { branches, branchId, load: reloadBranches, select } = useProjectBranch(projectRef)
const { layout, load: loadLayout, update: updateLayout } = useLayoutSettings()
let stopped = false
let runId = ''

const featureName = computed(() => (props.featureId || '').split('/').pop() || 'Feature')
const canRun = computed(() => Boolean(branchId.value && (props.mode === 'feature' ? ecosystem.value : plan.value)))
const currentBranch = computed(() => branches.value.find((item) => item.id === branchId.value) || null)

function togglePin() {
  pinned.value = !pinned.value
  void updateLayout({ branchPinned: pinned.value })
}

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

function closeBranchMenu() {
  branchMenuOpen.value = false
}

function toggleBranchMenu() {
  if (busy.value || merging.value || !branches.value.length) return
  branchMenuOpen.value = !branchMenuOpen.value
}

function closeBranchMenuOutside(event: PointerEvent) {
  if (!branchMenuOpen.value) return
  const picker = branchPicker.value
  if (picker && event.target instanceof Node && picker.contains(event.target)) return
  closeBranchMenu()
}

function errorText(cause: unknown) {
  return cause instanceof Error ? cause.message : String(cause)
}

async function selectBranch(id: string) {
  await select(id)
  await load()
}

async function chooseBranch(branch: ProjectBranch) {
  closeBranchMenu()
  if (branch.id === branchId.value) return
  await selectBranch(branch.id)
}

async function performMerge(source: ProjectBranch, target: ProjectBranch) {
  if (merging.value) return
  error.value = ''
  mergeNotice.value = ''
  try {
    if (branchId.value !== source.id) await selectBranch(source.id)
    merging.value = true
    try {
      await mergeBranch(props.project || '', source.id, target.id)
    } finally {
      merging.value = false
    }
    const message = integrationType.value === 'gitlab'
      ? `merge request created: ${source.name} → ${target.name}`
      : `merged: ${source.name} → ${target.name}`
    await reloadBranches()
    if (integrationType.value === 'local') {
      await select(target.id)
      await load()
    }
    mergeNotice.value = message
  } catch (cause) {
    error.value = errorText(cause)
  }
}

function requestMerge(branch: ProjectBranch) {
  if (busy.value || merging.value || branch.main) return
  closeBranchMenu()
  const mains = branches.value.filter((item) => item.main)
  if (!mains.length) {
    error.value = 'Project has no main branch'
    return
  }
  if (mains.length === 1) {
    void performMerge(branch, mains[0])
    return
  }
  pendingMergeSource.value = branch
  mergeTargets.value = mains
  mergeTargetId.value = mains[0].id
  void nextTick(() => mergeDialog.value?.showModal())
}

function submitMergeTarget() {
  const target = mergeTargets.value.find((item) => item.id === mergeTargetId.value)
  const source = pendingMergeSource.value
  if (!source || !target) return
  mergeDialog.value?.close()
  void performMerge(source, target)
}

function openNewBranch() {
  closeBranchMenu()
  newBranchName.value = ''
  newBranchError.value = ''
  void nextTick(() => newBranchDialog.value?.showModal())
}

async function submitNewBranch() {
  const name = newBranchName.value.trim()
  if (!name) {
    newBranchError.value = 'Branch name is required'
    return
  }
  newBranchBusy.value = true
  newBranchError.value = ''
  try {
    const created = await createBranch(props.project || '', name)
    newBranchDialog.value?.close()
    mergeNotice.value = ''
    await reloadBranches()
    await select(created.id)
    await load()
  } catch (cause) {
    newBranchError.value = errorText(cause)
  } finally {
    newBranchBusy.value = false
  }
}

function askDeleteBranch(branch: ProjectBranch) {
  if (branch.main) return
  closeBranchMenu()
  pendingDeleteBranch.value = branch
  deleteBranchError.value = ''
  void nextTick(() => deleteBranchDialog.value?.showModal())
}

async function submitDeleteBranch() {
  const branch = pendingDeleteBranch.value
  if (!branch) return
  const wasCurrent = branch.id === branchId.value
  deleteBranchBusy.value = true
  deleteBranchError.value = ''
  try {
    await deleteBranch(props.project || '', branch.id)
    deleteBranchDialog.value?.close()
    pendingDeleteBranch.value = null
    await reloadBranches()
    if (wasCurrent) {
      const main = branches.value.find((item) => item.main)
      if (main) await select(main.id)
    }
    await load()
  } catch (cause) {
    deleteBranchError.value = errorText(cause)
  } finally {
    deleteBranchBusy.value = false
  }
}

async function poll() {
  for (let attempt = 0; attempt < 240 && !stopped; attempt += 1) {
    await new Promise((resolve) => setTimeout(resolve, 1500))
    const state = await getPlanHistory(runId)
    if (!['QUEUED', 'RUNNING', 'STOPPING'].includes(state.status)) return
  }
}

onMounted(() => { void load(); void (async () => { await loadLayout(); pinned.value = layout.value.branchPinned })(); document.addEventListener('pointerdown', closeBranchMenuOutside) })
watch(() => [props.mode, props.featureId, props.project, props.initialPlan, branchId.value], () => { error.value = ''; branchMenuOpen.value = false; if (branchId.value) void load() })
onBeforeUnmount(() => { stopped = true; document.removeEventListener('pointerdown', closeBranchMenuOutside) })
</script>
