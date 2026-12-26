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
  <section class="run-bar" :class="{ 'is-floating': !pinned, 'has-notice': Boolean(mergeNotice), 'has-menu': branchMenuOpen || planMenuOpen || ecosystemMenuOpen, 'is-toolbar': variant === 'toolbar' }">
    <div class="run-bar-fields">
      <div v-if="fileDisplayPath" class="run-bar-field run-bar-file-field">
        <span>File</span>
        <div class="run-bar-file-row">
          <img v-if="variant === 'toolbar'" class="run-file-logo" src="/code-mark.svg" alt="" aria-hidden="true" width="16" height="16">
          <span class="run-bar-file-name" :title="fileDisplayPath">{{ fileDisplayPath }}</span>
          <span class="run-bar-save-wrap">
            <button class="btn btn-ghost run-bar-save" type="button" :disabled="saving || saveDisabled" :aria-disabled="saving || saveDisabled || saveReadonly" :title="saveTitle" aria-label="Save" @click="requestSave">
              <AppIcon name="save-floppy" :size="14" />
            </button>
            <SaveBranchHint :open="showSaveHint" :message="readonlyMessage" @close="showSaveHint = false" />
            <span v-if="savedNotice" class="run-bar-saved-hint" role="status">Saved</span>
          </span>
        </div>
      </div>
      <span v-if="fileDisplayPath" class="run-bar-separator run-bar-file-separator" aria-hidden="true"></span>
      <div v-if="mode === 'feature'" class="run-bar-field run-bar-plan run-bar-feature-plan">
        <span>Plan</span>
        <div ref="ecosystemPicker" class="plan-picker">
          <button class="branch-trigger" type="button" :title="temporaryPlanName || featureName" :disabled="busy || !ecosystems.length" :aria-expanded="ecosystemMenuOpen" aria-haspopup="menu" @click="toggleEcosystemMenu">
            <AppIcon v-if="variant === 'toolbar'" name="file-play" :size="12" class="run-toolbar-icon" />
            <span class="branch-name">{{ temporaryPlanName || featureName }}</span>
            <AppIcon name="chevron" :size="11" class="branch-chevron" :class="{ 'is-open': ecosystemMenuOpen }" />
          </button>
          <div v-if="ecosystemMenuOpen" class="branch-menu ecosystem-menu" role="menu">
            <div class="branch-menu-list">
              <button v-for="item in ecosystems" :key="item.ecosystemId" class="branch-menu-branch" :class="{ 'is-current': item.ecosystemId === ecosystem }" type="button" role="menuitem" @click="chooseEcosystem(item)">
                <AppIcon v-if="item.ecosystemId === ecosystem" name="chevron" :size="11" class="branch-menu-arrow" />
                <span v-else class="branch-menu-arrow-spacer" aria-hidden="true"></span>
                <span class="branch-menu-name">{{ item.name }}</span>
              </button>
            </div>
          </div>
        </div>
      </div>
      <div v-else class="run-bar-field run-bar-plan">
        <span>Plan</span>
        <div ref="planPicker" class="plan-picker">
          <button class="branch-trigger" type="button" :title="currentPlanTitle || currentPlanLabel" :disabled="busy || (!plans.length && !features.length)" :aria-expanded="planMenuOpen" aria-haspopup="menu" @click="togglePlanMenu">
            <AppIcon v-if="variant === 'toolbar'" name="file-play" :size="12" class="run-toolbar-icon" />
            <span class="branch-name">{{ currentPlanLabel }}</span>
            <AppIcon name="chevron" :size="11" class="branch-chevron" :class="{ 'is-open': planMenuOpen }" />
          </button>
          <div v-if="planMenuOpen" ref="planMenu" class="branch-menu plan-menu" role="menu">
            <div class="plan-menu-section">plans</div>
            <div class="branch-menu-list">
              <div v-for="item in plans" :key="item.planId" class="branch-menu-row" :class="{ 'is-current': !temporaryTarget && item.planId === plan }">
                <button class="branch-menu-branch" type="button" role="menuitem" :disabled="busy" @click="choosePlan(item)">
                  <AppIcon v-if="!temporaryTarget && item.planId === plan" name="chevron" :size="11" class="branch-menu-arrow" />
                  <span v-else class="branch-menu-arrow-spacer" aria-hidden="true"></span>
                  <span class="branch-menu-name">{{ planOptionLabel(item) }}</span>
                </button>
              </div>
              <div v-if="!plans.length" class="plan-menu-empty">No existing plans</div>
            </div>
            <div class="branch-menu-separator"></div>
            <div class="plan-menu-section">features</div>
            <div class="branch-menu-list plan-feature-list">
              <button v-for="feature in features" :key="feature.featureId" class="branch-menu-branch plan-menu-feature" :class="{ 'is-active': activeFeature?.featureId === feature.featureId }" type="button" role="menuitem" :disabled="busy" @click="openFeatureMenu(feature, $event)">
                <span class="branch-menu-arrow-spacer" aria-hidden="true"></span>
                <span class="branch-menu-name">{{ featureOptionLabel(feature) }}</span>
                <AppIcon name="chevron" :size="11" class="plan-menu-feature-arrow" />
              </button>
              <div v-if="!features.length" class="plan-menu-empty">No features</div>
            </div>
            <div v-if="activeFeature" class="plan-submenu" :style="{ top: `${featureMenuTop}px` }" role="menu">
              <div class="plan-submenu-title">ecosystems</div>
              <div class="branch-menu-list plan-submenu-list">
                <button v-for="item in ecosystems" :key="item.ecosystemId" class="branch-menu-branch" type="button" role="menuitem" :disabled="busy" @click="selectTemporaryTarget(activeFeature, item)">
                  <span class="branch-menu-name">{{ item.name }}</span>
                </button>
                <div v-if="!ecosystems.length" class="plan-menu-empty">No ecosystems</div>
              </div>
            </div>
          </div>
        </div>
      </div>
      <button class="btn run-bar-run" type="button" :disabled="busy || !canRun" title="Run" aria-label="Run" @click="run">
        <AppIcon name="play" :size="14" />
      </button>
      <span v-if="props.project && showBranchControl" class="run-bar-separator" aria-hidden="true"></span>
      <div v-if="props.project && showBranchControl" class="run-bar-field run-bar-branch">
        <span>Branch</span>
        <div ref="branchPicker" class="branch-picker">
          <button class="branch-trigger" type="button" :title="'Branch: ' + (currentBranch?.name || '')" :disabled="busy || merging || pushing || pulling || !branches.length" :aria-expanded="branchMenuOpen" aria-haspopup="menu" @click="toggleBranchMenu">
            <AppIcon v-if="variant === 'toolbar'" name="branch" :size="12" class="run-toolbar-icon" />
            <span class="branch-name">{{ currentBranch?.name || 'Loading branches…' }}</span>
            <span v-if="currentBranch?.buildStatus" class="branch-menu-status" :class="'is-' + currentBranch.buildStatus.toLowerCase()">{{ currentBranch.buildStatus }}</span>
            <span v-if="merging || pushing || pulling" class="branch-spinner" aria-hidden="true"></span>
            <AppIcon name="chevron" :size="11" class="branch-chevron" :class="{ 'is-open': branchMenuOpen }" />
          </button>
          <div v-if="branchMenuOpen" ref="branchMenuRef" class="branch-menu" :class="{ 'has-context': branchContextBranch }" role="menu">
            <div class="branch-menu-list" @scroll="branchContextId = null">
              <div v-for="branch in regularBranches" :key="branch.id" class="branch-menu-row" :class="{ 'is-current': branch.id === branchId }">
                <button class="branch-menu-branch branch-menu-row-trigger" type="button" role="menuitem" :aria-label="'Branch actions for ' + branch.name" :aria-expanded="branchContextId === branch.id" aria-haspopup="menu" @click.stop="toggleBranchActions(branch, $event)">
                  <AppIcon v-if="branch.id === branchId" name="chevron" :size="11" class="branch-menu-arrow" />
                  <span v-else class="branch-menu-arrow-spacer" aria-hidden="true"></span>
                  <span class="branch-menu-name">{{ branch.name }}</span>
                  <AppIcon name="chevron" :size="11" class="branch-menu-submenu-chevron" />
                </button>
              </div>
            </div>
            <div v-if="branchContextBranch" class="branch-context-menu" :style="{ top: branchContextTop + 'px' }" role="menu" :aria-label="'Actions for ' + branchContextBranch.name">
              <button class="branch-context-item" type="button" role="menuitem" :disabled="branchContextBranch.id === branchId || busy || merging || pushing || pulling" @click.stop="chooseBranch(branchContextBranch)"><span>select</span></button>
              <div v-if="branchContextBranch.kind === 'normal'" class="branch-context-separator"></div>
              <button v-if="branchContextBranch.kind === 'normal'" class="branch-context-item" type="button" role="menuitem" :disabled="busy || merging || pushing || pulling" @click.stop="requestMerge(branchContextBranch)"><AppIcon name="merge-request" :size="12" class="branch-context-icon branch-context-merge" /><span>merge</span></button>
              <button v-if="branchContextBranch.kind === 'normal'" class="branch-context-item" type="button" role="menuitem" :disabled="busy || merging || pushing || pulling" @click.stop="requestPull(branchContextBranch)"><AppIcon name="arrow-down" :size="12" class="branch-context-icon branch-context-pull" /><span>pull</span></button>
              <button v-if="branchContextBranch.kind === 'normal'" class="branch-context-item" type="button" role="menuitem" :disabled="busy || merging || pushing || pulling" @click.stop="requestPush(branchContextBranch)"><AppIcon name="arrow-up" :size="12" class="branch-context-icon branch-context-push" /><span>push</span></button>
              <button v-if="branchContextBranch.kind !== 'main'" class="branch-context-item is-danger" type="button" role="menuitem" :disabled="busy || merging || pushing || pulling" @click.stop="askDeleteBranch(branchContextBranch)"><AppIcon name="trash" :size="12" class="branch-context-icon branch-context-delete" /><span>delete</span></button>
              <div v-if="branchContextBranch.kind === 'normal'" class="branch-context-separator"></div>
              <label v-if="branchContextBranch.kind === 'normal'" class="branch-context-item branch-context-check" @click.stop>
                <input type="checkbox" :checked="branchContextBranch.autoMerge === true" :disabled="busy || merging || pushing || pulling || autoMergeSaving" @change="toggleBranchAutoMerge(branchContextBranch, ($event.target as HTMLInputElement).checked)">
                <span>auto-merge MR</span>
              </label>
            </div>
            <div class="branch-menu-separator"></div>
            <button class="branch-menu-create" type="button" :disabled="busy || merging || pushing || pulling" @click="openNewBranch"><AppIcon name="plus" :size="11" /><span>create new branch</span></button>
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
      <label class="branch-auto-merge"><input v-model="newBranchAutoMerge" type="checkbox"><span>auto-merge MR when pipeline succeeds</span></label>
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
import SaveBranchHint from './SaveBranchHint.vue'
import { getEcosystems, getFeatures, getPlanHistory, getPlans, getProjects, getUserSettings, startFeature, startPlan, createBranch, deleteBranch, mergeBranch, pushBranch, pullBranch, updateBranchAutoMerge } from '../api/catalog'
import type { EcosystemSummary, Feature, Plan, ProjectBranch } from '../api/types'
import { useProjectBranch } from '../composables/useProjectBranch'
import { useLayoutSettings } from '../composables/useLayoutSettings'
import { projectRelativePath } from '../api/display'
import { showPlanPanel } from '../ui/planPanel'


const props = withDefaults(defineProps<{
  mode: 'feature' | 'plan'
  featureId?: string
  project?: string
  initialPlan?: string
  fileName?: string
  saving?: boolean
  saveReadonly?: boolean
  saveDisabled?: boolean
  savedToken?: number
  variant?: 'default' | 'toolbar'
  temporaryPlanName?: string
}>(), { variant: 'toolbar' })
const emit = defineEmits<{ 'update:ecosystem': [value: string]; save: [] }>()
const ecosystems = ref<EcosystemSummary[]>([])
const features = ref<Feature[]>([])
const plans = ref<Plan[]>([])
const ecosystem = ref('')
const plan = ref('')
const busy = ref(false)
const error = ref('')
const showSaveHint = ref(false)
const savedNotice = ref(false)
let savedNoticeTimer: number | undefined
const pinned = ref(false)
const integrationType = ref('local')
const showBranchControl = computed(() => integrationType.value !== 'local')
const branchMenuOpen = ref(false)
const branchMenuRef = ref<HTMLElement | null>(null)
const branchPicker = ref<HTMLElement | null>(null)
const branchContextId = ref<string | null>(null)
const branchContextTop = ref(0)
const ecosystemMenuOpen = ref(false)
const ecosystemPicker = ref<HTMLElement | null>(null)
const planMenuOpen = ref(false)
const planPicker = ref<HTMLElement | null>(null)
const planMenu = ref<HTMLElement | null>(null)
const activeFeature = ref<Feature | null>(null)
const temporaryTarget = ref<{ feature: Feature; ecosystem: EcosystemSummary } | null>(null)
const featureMenuTop = ref(0)
const merging = ref(false)
const pushing = ref(false)
const pulling = ref(false)
const mergeNotice = ref('')
const newBranchDialog = ref<HTMLDialogElement | null>(null)
const newBranchName = ref('')
const newBranchAutoMerge = ref(false)
const newBranchError = ref('')
const newBranchBusy = ref(false)
const autoMergeSaving = ref(false)
const mergeDialog = ref<HTMLDialogElement | null>(null)
const mergeTargets = ref<ProjectBranch[]>([])
const mergeTargetId = ref('')
const pendingMergeSource = ref<ProjectBranch | null>(null)
const deleteBranchDialog = ref<HTMLDialogElement | null>(null)
const pendingDeleteBranch = ref<ProjectBranch | null>(null)
const deleteBranchError = ref('')
const deleteBranchBusy = ref(false)
const projectRef = computed(() => props.project || '')
const { branches, branchId, readonlyMessage, load: reloadBranches, select } = useProjectBranch(projectRef)
const { layout, load: loadLayout, update: updateLayout } = useLayoutSettings()
let stopped = false
let runId = ''

const regularBranches = computed(() => branches.value.filter((branch) => branch.kind !== 'commit'))
const branchContextBranch = computed(() => branches.value.find((branch) => branch.id === branchContextId.value) || null)
const currentFeature = computed(() => features.value.find((item) => item.featureId === props.featureId) || null)
const featureName = computed(() => {
  const name = currentFeature.value?.name?.trim()
  if (name) return name
  return ((props.featureId || '').split('/').pop() || 'Feature').replace(/\.rfl$/, '')
})
const currentFeaturePath = computed(() => props.featureId ? projectRelativePath(props.featureId, props.project || '') : '')
const fileDisplayPath = computed(() => props.fileName || '')
const canRun = computed(() => Boolean(branchId.value && (props.mode === 'feature' ? ecosystem.value : (temporaryTarget.value || plan.value))))
const currentBranch = computed(() => branches.value.find((item) => item.id === branchId.value) || null)
const currentEcosystem = computed(() => ecosystems.value.find((item) => item.ecosystemId === ecosystem.value) || null)
const currentPlan = computed(() => plans.value.find((item) => item.planId === plan.value) || null)
const currentPlanTitle = computed(() => temporaryTarget.value
  ? `${projectRelativePath(temporaryTarget.value.feature.featureId, props.project || '')} | ${temporaryTarget.value.ecosystem.name}`
  : (currentPlan.value?.planId ? projectRelativePath(currentPlan.value.planId, props.project || '') : ''))
const currentPlanLabel = computed(() => temporaryTarget.value
  ? `${featureOptionLabel(temporaryTarget.value.feature)} | ${temporaryTarget.value.ecosystem.name}`
  : (currentPlan.value ? planOptionLabel(currentPlan.value) : (plans.value.length ? 'Select plan' : (features.value.length ? 'Select plan or feature' : 'No existing plans'))))

const saveTitle = computed(() => props.saveDisabled ? 'Preview only' : props.saving ? 'Saving…' : props.saveReadonly ? 'Read-only' : 'Save')

function requestSave() {
  if (props.saving || props.saveDisabled) return
  if (props.saveReadonly) { showSaveHint.value = true; return }
  emit('save')
}

function clearSavedNotice() {
  savedNotice.value = false
  if (savedNoticeTimer) {
    window.clearTimeout(savedNoticeTimer)
    savedNoticeTimer = undefined
  }
}

function togglePin() {
  pinned.value = !pinned.value
  void updateLayout({ branchPinned: pinned.value })
}

async function load() {
  if (!branchId.value) return
  try {
    const [allPlans, allEcosystems, allProjects, allFeatures] = await Promise.all([getPlans(branchId.value), getEcosystems(branchId.value), getProjects(), getFeatures(branchId.value)])
    integrationType.value = allProjects.find((item) => item.id === props.project)?.integrationType || 'local'
    plans.value = allPlans.filter((item) => item.planId)
    features.value = allFeatures.filter((item) => item.featureId && (!props.project || item.featureId.startsWith(`/${props.project}/`)))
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
  setEcosystem(match?.features?.find((feature) => feature.featureId === props.featureId)?.ecosystemId || ecosystems.value[0]?.ecosystemId || '')
}

function setEcosystem(value: string) {
  ecosystem.value = value
  emit('update:ecosystem', value)
}

function planOptionLabel(item: Plan) {
  return item.displayName || item.name || item.planId || ''
}

function featureOptionLabel(feature: Feature) {
  return feature.name || feature.featureId.split('/').pop() || feature.featureId
}

async function loadPlan() {
  temporaryTarget.value = null
  const preferred = props.initialPlan || plans.value.find((item) => !props.project || item.planId?.startsWith(`/${props.project}/`))?.planId || plans.value[0]?.planId || ''
  plan.value = preferred
}

async function run() {
  if (!canRun.value || busy.value) return
  busy.value = true
  error.value = ''
  stopped = false
  try {
    const target = temporaryTarget.value
    const started = target
      ? await startFeature(target.feature.featureId, target.ecosystem.ecosystemId, branchId.value)
      : props.mode === 'feature'
        ? await startFeature(props.featureId || '', ecosystem.value, branchId.value)
        : await startPlan(plan.value, branchId.value)
    runId = started.id
    showPlanPanel({ project: props.project || '', onlyPlan: started.planId, onlyPlanName: started.planName, includeTemporary: props.mode === 'feature' || Boolean(target), focusPlan: started.planId, open: true, unfold: true })
    await poll()
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
  } finally {
    busy.value = false
  }
}

function closeBranchMenu() {
  branchMenuOpen.value = false
  branchContextId.value = null
  branchContextTop.value = 0
}

function toggleBranchMenu() {
  if (busy.value || merging.value || pushing.value || pulling.value || !branches.value.length) return
  closePlanMenu()
  ecosystemMenuOpen.value = false
  branchMenuOpen.value = !branchMenuOpen.value
  if (!branchMenuOpen.value) branchContextId.value = null
}

function toggleBranchActions(branch: ProjectBranch, event: MouseEvent) {
  if (busy.value || merging.value || pushing.value || pulling.value) return
  if (branchContextId.value === branch.id) {
    branchContextId.value = null
    return
  }
  const trigger = event.currentTarget
  branchContextId.value = branch.id
  branchContextTop.value = 0
  void nextTick(() => {
    const menu = branchMenuRef.value
    if (!menu || !(trigger instanceof HTMLElement)) return
    const row = trigger.closest('.branch-menu-row')
    const name = row?.querySelector('.branch-menu-name')
    const anchor = (name instanceof HTMLElement ? name : row)
    if (!(anchor instanceof HTMLElement)) return
    const zoom = Number.parseFloat(getComputedStyle(document.body).zoom) || 1
    branchContextTop.value = Math.max(0, (anchor.getBoundingClientRect().top - menu.getBoundingClientRect().top) / zoom)
  })
}

function closePlanMenu() {
  planMenuOpen.value = false
  activeFeature.value = null
}

function togglePlanMenu() {
  if (busy.value || (!plans.value.length && !features.value.length)) return
  closeBranchMenu()
  ecosystemMenuOpen.value = false
  planMenuOpen.value = !planMenuOpen.value
  if (!planMenuOpen.value) activeFeature.value = null
}

function choosePlan(item: Plan) {
  if (busy.value || !item.planId) return
  temporaryTarget.value = null
  plan.value = item.planId
  closePlanMenu()
}

function openFeatureMenu(feature: Feature, event: MouseEvent) {
  if (busy.value) return
  activeFeature.value = feature
  const menu = planMenu.value
  const target = event.currentTarget
  if (menu && target instanceof HTMLElement) {
    const zoom = Number.parseFloat(getComputedStyle(document.body).zoom) || 1
    featureMenuTop.value = Math.max(0, (target.getBoundingClientRect().top - menu.getBoundingClientRect().top) / zoom)
  }
}

function toggleEcosystemMenu() {
  if (busy.value || !ecosystems.value.length) return
  closeBranchMenu()
  closePlanMenu()
  ecosystemMenuOpen.value = !ecosystemMenuOpen.value
}

function chooseEcosystem(item: EcosystemSummary) {
  setEcosystem(item.ecosystemId)
  ecosystemMenuOpen.value = false
}

function selectTemporaryTarget(feature: Feature, item: EcosystemSummary) {
  if (busy.value) return
  temporaryTarget.value = { feature, ecosystem: item }
  closePlanMenu()
}

function closeMenusOutside(event: PointerEvent) {
  const target = event.target
  if (!(target instanceof Node)) return
  if (branchMenuOpen.value && !(branchPicker.value?.contains(target))) closeBranchMenu()
  else if (branchContextId.value && !(target instanceof Element && (target.closest('.branch-context-menu') || target.closest('.branch-menu-row-trigger')))) branchContextId.value = null
  if (planMenuOpen.value && !(planPicker.value?.contains(target))) closePlanMenu()
  if (ecosystemMenuOpen.value && !(ecosystemPicker.value?.contains(target))) ecosystemMenuOpen.value = false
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
  if (busy.value || merging.value || pushing.value || pulling.value || branch.kind !== 'normal') return
  closeBranchMenu()
  const mains = branches.value.filter((item) => item.kind === 'main')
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

async function requestPull(branch: ProjectBranch) {
  if (busy.value || merging.value || pushing.value || pulling.value || branch.kind !== 'normal') return
  closeBranchMenu()
  error.value = ''
  mergeNotice.value = ''
  pulling.value = true
  try {
    await pullBranch(props.project || '', branch.id)
    await reloadBranches()
    if (branch.id === branchId.value) {
      window.location.reload()
      return
    }
    mergeNotice.value = `pulled: ${branch.name}`
  } catch (cause) {
    error.value = errorText(cause)
  } finally {
    pulling.value = false
  }
}

async function requestPush(branch: ProjectBranch) {
  if (busy.value || merging.value || pushing.value || pulling.value || branch.kind !== 'normal') return
  closeBranchMenu()
  error.value = ''
  mergeNotice.value = ''
  pushing.value = true
  try {
    await pushBranch(props.project || '', branch.id)
    await reloadBranches()
    mergeNotice.value = `pushed: ${branch.name}`
  } catch (cause) {
    error.value = errorText(cause)
  } finally {
    pushing.value = false
  }
}

function submitMergeTarget() {
  const target = mergeTargets.value.find((item) => item.id === mergeTargetId.value)
  const source = pendingMergeSource.value
  if (!source || !target) return
  mergeDialog.value?.close()
  void performMerge(source, target)
}

async function toggleBranchAutoMerge(branch: ProjectBranch, autoMerge: boolean) {
  autoMergeSaving.value = true
  error.value = ''
  try {
    await updateBranchAutoMerge(props.project || '', branch.id, autoMerge)
    await reloadBranches()
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
    await reloadBranches().catch(() => undefined)
  } finally {
    autoMergeSaving.value = false
  }
}

async function openNewBranch() {
  closeBranchMenu()
  newBranchName.value = ''
  newBranchAutoMerge.value = false
  newBranchError.value = ''
  try {
    const settings = await getUserSettings()
    newBranchAutoMerge.value = Boolean(settings.autoMergeMergeRequests)
  } catch { /* Use the unchecked default. */ }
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
    const created = await createBranch(props.project || '', name, newBranchAutoMerge.value)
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
  if (branch.kind === 'main') return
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
      const main = branches.value.find((item) => item.kind === 'main')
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

onMounted(() => { void load(); void (async () => { await loadLayout(); pinned.value = layout.value.branchPinned })(); document.addEventListener('pointerdown', closeMenusOutside) })
watch(() => [props.mode, props.featureId, props.project, props.initialPlan, branchId.value], () => { error.value = ''; branchMenuOpen.value = false; ecosystemMenuOpen.value = false; closePlanMenu(); if (branchId.value) void load() })
watch(() => [props.saveReadonly, props.fileName], () => { showSaveHint.value = false; clearSavedNotice() })
watch(() => props.saving, (saving) => { if (saving) clearSavedNotice() })
watch(() => props.savedToken, (token) => {
  if (!token) return
  clearSavedNotice()
  savedNotice.value = true
  savedNoticeTimer = window.setTimeout(() => {
    savedNotice.value = false
    savedNoticeTimer = undefined
  }, 3000)
})
onBeforeUnmount(() => { stopped = true; if (savedNoticeTimer) window.clearTimeout(savedNoticeTimer); document.removeEventListener('pointerdown', closeMenusOutside) })
</script>
