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
  <div class="content project-page">
    <RunBar mode="plan" :project="projectName" />
    <section class="project-heading"><div><h1>{{ projectTitle }}</h1><p>{{ project?.description || 'Project workspace' }}</p></div><div class="project-heading-meta"><span class="soft-pill">{{ project?.builtIn ? 'built-in project' : project?.integrationType || 'project' }}</span></div></section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <section class="panel project-section" style="margin-bottom:14px">
      <div class="project-section-head"><div><div class="eyebrow">DRAFTS</div><h2>Project drafts</h2></div><div class="vue-actions"><span class="soft-pill">{{ drafts.length }} draft{{ drafts.length === 1 ? '' : 's' }}</span><button class="btn btn-primary" type="button" @click="draftDialog?.showModal()">New draft</button></div></div>
      <div v-if="!drafts.length" class="vue-empty">No drafts yet. Create a draft to edit the project without touching its files.</div>
      <div v-for="draft in drafts" :key="draft.id" class="project-draft-row" :class="{ 'is-selected': draft.folder === selectedDraft?.folder }"><div class="project-draft-copy"><strong>{{ draft.name }}</strong><small class="vue-meta">draft</small></div><div class="vue-actions"><button v-if="draft.folder !== selectedDraft?.folder" class="btn btn-ghost" type="button" @click="openDraft(draft)">Open</button><button class="btn btn-ghost" type="button" @click="renameDraft(draft)">Rename</button><button class="btn btn-ghost" type="button" @click="applyDraft(draft)">Create MR</button><button class="btn btn-ghost" type="button" @click="deleteDraft(draft)">Remove</button></div></div>
      <div v-if="selectedDraft" class="vue-empty">Editing “{{ selectedDraft.name }}”. Changes are applied from this draft.</div>
    </section>
    <section class="panel project-section" style="margin-bottom:14px">
      <div class="project-section-head"><div><div class="eyebrow">PROJECT FILES</div><h2>Open a file</h2></div><RouterLink class="btn btn-ghost" :to="{ path: '/project-settings', query: { projectId: projectName } }">Settings</RouterLink></div>
      <div class="vue-empty">Use the project tree on the left to open features, plans, ecosystems and resources.</div>
    </section>
    <section class="panel project-section" style="margin-bottom:14px">
      <div class="project-section-head"><div><div class="eyebrow">PLANS</div><h2>Plans</h2></div><div class="vue-actions"><span class="soft-pill">{{ plans.length }}</span><button v-if="selectedDraft" class="btn btn-ghost" type="button" @click="createItem('plan')">New plan</button></div></div>
      <div v-if="!plans.length" class="vue-empty">No plans in this project yet.</div>
      <div v-for="plan in plans" :key="plan.path || plan.plan" class="project-item">
        <code class="project-plan-name">{{ plan.displayName || plan.name || plan.path }}</code><span class="project-badge">features: {{ plan.features?.length || 0 }}</span>
        <span class="project-item-end"><RouterLink class="vue-meta" :to="{ path: '/plan-edit', query: { planId: plan.path || plan.plan, projectId: projectName } }">{{ projectRelativePath(String(plan.path || plan.plan || ''), projectName) }}</RouterLink><button class="project-run-play" type="button" title="Run plan" @click="runPlan(plan.path || plan.plan || '')"><AppIcon name="play" :size="11" /></button></span>
      </div>
    </section>
    <section class="panel project-section" style="margin-bottom:14px">
      <div class="project-section-head"><div><div class="eyebrow">FEATURES</div><h2>Features</h2></div><div class="vue-actions"><span class="soft-pill">{{ features.length }}</span><button v-if="selectedDraft" class="btn btn-ghost" type="button" @click="createItem('feature')">New feature</button></div></div>
      <div v-if="!features.length" class="vue-empty">No features in this project yet.</div>
      <RouterLink v-for="feature in features" :key="feature.feature" class="project-item" :to="{ path: '/feature-edit', query: { featureId: feature.feature, projectId: projectName } }"><code class="project-feature-name">{{ feature.name || feature.feature }}</code><span class="project-badge">steps: {{ steps(feature) }}</span><span class="project-item-end vue-meta">{{ projectRelativePath(feature.feature, projectName) }}</span></RouterLink>
    </section>
    <section class="panel project-section">
      <div class="project-section-head"><div><div class="eyebrow">ECOSYSTEMS</div><h2>Ecosystems</h2></div><div class="vue-actions"><span class="soft-pill">{{ ecosystems.length }}</span><button v-if="selectedDraft" class="btn btn-ghost" type="button" @click="createItem('ecosystem')">New ecosystem</button></div></div>
      <div v-if="!ecosystems.length" class="vue-empty">No ecosystems in this project yet.</div>
      <RouterLink v-for="ecosystem in ecosystems" :key="ecosystem.name" class="project-item" :to="{ path: '/ecosystem-edit', query: { ecosystem: ecosystem.name, workspace: projectName, projectId: projectName } }"><code class="project-feature-name">{{ ecosystem.name }}</code><span class="project-badge">units: {{ units(ecosystem) }}</span><span class="project-item-end vue-meta">ecosystems/{{ ecosystem.name }}/{{ ecosystem.name }}.json</span></RouterLink>
    </section>
    <div v-if="runMessage" class="project-plan-run" style="margin:12px 0 0">{{ runMessage }}</div>
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>project files</span><span class="footer-spacer"></span><span class="mono">project</span></footer>
  </div>
  <dialog ref="draftDialog" class="create-dialog add-project-dialog"><div class="create-dialog-body"><div class="create-dialog-head"><div><div class="eyebrow">DRAFT</div><h2>New draft</h2></div><button class="icon-button" type="button" @click="draftDialog?.close()"><AppIcon name="x" /></button></div><div class="vue-form" style="padding:0"><label>Draft name<input v-model="draftName"></label></div><div v-if="draftError" class="page-error">{{ draftError }}</div><div class="vue-dialog-actions"><button class="btn btn-ghost" type="button" @click="draftDialog?.close()">Cancel</button><button class="btn btn-primary" type="button" @click="createDraft">Create draft</button></div></div></dialog>
</template>
<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import RunBar from '../components/RunBar.vue'
import { api, jsonRequest } from '../api/client'
import { startPlan } from '../api/catalog'
import { showPlanPanel } from '../ui/planPanel'
import { projectRelativePath } from '../api/display'
import type { EcosystemSummary, FeatureSummary, PlanSummary, Project } from '../api/types'
const route = useRoute()
const router = useRouter()
const projectName = computed(() => String(route.query.projectId || ''))
const projectTitle = computed(() => project.value?.name || projectName.value)
const draftParam = computed(() => String(route.query.draft || ''))
const activeRoot = computed(() => selectedDraft.value ? `${projectName.value}/${selectedDraft.value.folder}` : projectName.value)
function visiblePath(path: string) {
  const prefix = `${activeRoot.value}/`
  if (!path.startsWith(prefix)) return false
  return !path.slice(prefix.length).split('/').some((part) => part.startsWith('.'))
}
interface Draft { id: string; projectId: string; name: string; folder: string }
const projects = ref<Project[]>([])
const drafts = ref<Draft[]>([])
const selectedDraft = ref<Draft | null>(null)
const draftDialog = ref<HTMLDialogElement | null>(null)
const draftName = ref('')
const draftError = ref('')
const features = ref<FeatureSummary[]>([])
const plans = ref<PlanSummary[]>([])
const ecosystems = ref<EcosystemSummary[]>([])
const error = ref('')
const runMessage = ref('')
const project = computed(() => projects.value.find((item) => (item.projectId || item.name) === projectName.value) || null)
function steps(feature: FeatureSummary) { return (feature.scenarios || []).reduce((total, scenario) => total + Number(scenario.steps || 0), 0) }
function units(ecosystem: EcosystemSummary) { return Object.values(ecosystem.tags || {}).reduce((total, value) => total + Number(value || 0), 0) }
async function loadDrafts() {
  const project = projects.value.find((item) => (item.projectId || item.name) === projectName.value)
  if (!project) return
  try {
    drafts.value = await api<Draft[]>(`/api/projects/${project.id}/drafts`)
    selectedDraft.value = drafts.value.find((draft) => draft.folder === draftParam.value) || null
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function load() {
  showPlanPanel({ project: projectName.value, open: false })
  try {
    const [p, f, pl, e] = await Promise.all([api<Project[]>('/api/projects'), api<FeatureSummary[]>('/tests-api/api/feature/catalog'), api<PlanSummary[]>('/tests-api/api/feature/plan/plans'), api<EcosystemSummary[]>('/launcher-api/api/ecosystems')])
    projects.value = p
    await loadDrafts()
    features.value = f.filter((item) => visiblePath(String(item.feature || '')))
    plans.value = pl.filter((item) => visiblePath(String(item.path || item.plan || '')))
    ecosystems.value = e.filter((item) => item.ecosystemId === `${activeRoot.value}/${item.name}`)
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
function openPlanPanel(path: string) { showPlanPanel({ project: projectName.value, onlyPlan: path, focusPlan: path, open: true, unfold: true }) }
function openDraft(draft: Draft) { router.push({ path: '/project', query: { projectId: projectName.value, draft: draft.folder } }) }
async function createDraft() {
  const project = projects.value.find((item) => (item.projectId || item.name) === projectName.value)
  if (!project || !draftName.value.trim()) { draftError.value = 'Draft name is required.'; return }
  try { const draft = await api<Draft>(`/api/projects/${project.id}/drafts`, jsonRequest({ name: draftName.value.trim() })); draftDialog.value?.close(); draftName.value = ''; openDraft(draft) }
  catch (e) { draftError.value = e instanceof Error ? e.message : String(e) }
}
async function renameDraft(draft: Draft) {
  const project = projects.value.find((item) => (item.projectId || item.name) === projectName.value)
  const name = window.prompt('Draft name', draft.name)
  if (!project || !name?.trim()) return
  try { await api(`/api/projects/${project.id}/drafts/${draft.id}`, jsonRequest({ name: name.trim() }, 'PUT')); await loadDrafts() }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function deleteDraft(draft: Draft) {
  const project = projects.value.find((item) => (item.projectId || item.name) === projectName.value)
  if (!project || !window.confirm(`Delete draft “${draft.name}”?`)) return
  try { await api(`/api/projects/${project.id}/drafts/${draft.id}`, { method: 'DELETE' }); await load() }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function applyDraft(draft: Draft) {
  const project = projects.value.find((item) => (item.projectId || item.name) === projectName.value)
  if (!project || !window.confirm(`Apply draft “${draft.name}” and create a merge request?`)) return
  try { const result = await api<{ mergeRequestUrl?: string }>(`/api/projects/${project.id}/drafts/${draft.id}/apply`, { method: 'POST' }); runMessage.value = result.mergeRequestUrl ? `Merge request: ${result.mergeRequestUrl}` : 'Draft applied.'; await load() }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function createItem(kind: 'feature' | 'plan' | 'ecosystem') {
  if (!selectedDraft.value) return
  const raw = window.prompt(`New ${kind} name`, '')
  const name = (raw || '').trim().toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '')
  if (!name) return
  const root = activeRoot.value
  try {
    if (kind === 'feature') {
      await api('/tests-api/api/feature/source', jsonRequest({ feature: `${root}/${name}.rfl`, content: `Feature: ${name}\n\n  ${name} feature.\n` }))
      router.push({ path: '/feature-edit', query: { featureId: `${root}/${name}.rfl`, projectId: projectName.value, draft: root } })
    } else if (kind === 'plan') {
      await api('/tests-api/api/feature/plan/source', jsonRequest({ plan: `${root}/${name}.yaml`, content: `name: ${name}\ndisplayName: ${name}\nfeatures: []\n` }))
      router.push({ path: '/plan-edit', query: { planId: `${root}/${name}.yaml`, projectId: projectName.value, draft: root } })
    } else {
      await api('/launcher-api/api/ecosystems/source', jsonRequest({ ecosystemId: `${root}/${name}`, content: JSON.stringify({ name, version: '1.0.0' }, null, 2) + '\n' }))
      router.push({ path: '/ecosystem-edit', query: { ecosystem: name, workspace: root, projectId: projectName.value, draft: root } })
    }
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function runPlan(path: string) {
  if (!path) return
  runMessage.value = 'Starting plan…'
  try {
    await startPlan(path)
    openPlanPanel(path)
    runMessage.value = ''
  } catch (e) { runMessage.value = `Could not start plan: ${e instanceof Error ? e.message : e}` }
}
onMounted(load)
watch(projectName, load)
</script>
