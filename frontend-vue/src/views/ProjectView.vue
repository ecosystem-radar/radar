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
      <div class="project-section-head"><div><div class="eyebrow">PROJECT FILES</div><h2>Open a file</h2></div><RouterLink class="btn btn-ghost" :to="{ path: '/project-settings', query: { projectId: projectName, branchId: branchId } }">Settings</RouterLink></div>
      <div class="vue-empty">Use the project tree on the left to open features, plans, ecosystems and resources.</div>
    </section>
    <section class="panel project-section" style="margin-bottom:14px">
      <div class="project-section-head"><div><div class="eyebrow">PLANS</div><h2>Plans</h2></div><div class="vue-actions"><span class="soft-pill">{{ plans.length }}</span><button class="btn btn-ghost" type="button" :disabled="isMain" :title="isMain ? 'Main is read-only; create a branch' : 'New plan'" @click="createItem('plan')">New plan</button></div></div>
      <div v-if="!plans.length" class="vue-empty">No plans in this project yet.</div>
      <div v-for="plan in plans" :key="plan.planId" class="project-item">
        <code class="project-plan-name">{{ plan.displayName || plan.name || plan.planId }}</code><span class="project-badge">features: {{ plan.features?.length || 0 }}</span>
        <span class="project-item-end"><RouterLink class="vue-meta" :to="{ path: '/plan-edit', query: { planId: plan.planId, projectId: projectName, branchId: branchId } }">{{ projectRelativePath(String(plan.planId || ''), projectName) }}</RouterLink><button class="project-run-play" type="button" title="Run plan" @click="runPlan(plan.planId || '')"><AppIcon name="play" :size="11" /></button></span>
      </div>
    </section>
    <section class="panel project-section" style="margin-bottom:14px">
      <div class="project-section-head"><div><div class="eyebrow">FEATURES</div><h2>Features</h2></div><div class="vue-actions"><span class="soft-pill">{{ features.length }}</span><button class="btn btn-ghost" type="button" :disabled="isMain" :title="isMain ? 'Main is read-only; create a branch' : 'New feature'" @click="createItem('feature')">New feature</button></div></div>
      <div v-if="!features.length" class="vue-empty">No features in this project yet.</div>
      <RouterLink v-for="feature in features" :key="feature.featureId" class="project-item" :to="{ path: '/feature-edit', query: { featureId: feature.featureId, projectId: projectName, branchId: branchId } }"><code class="project-feature-name">{{ feature.name || feature.featureId }}</code><span class="project-badge">steps: {{ steps(feature) }}</span><span class="project-item-end vue-meta">{{ projectRelativePath(feature.featureId, projectName) }}</span></RouterLink>
    </section>
    <section class="panel project-section">
      <div class="project-section-head"><div><div class="eyebrow">ECOSYSTEMS</div><h2>Ecosystems</h2></div><div class="vue-actions"><span class="soft-pill">{{ ecosystems.length }}</span><button class="btn btn-ghost" type="button" :disabled="isMain" :title="isMain ? 'Main is read-only; create a branch' : 'New ecosystem'" @click="createItem('ecosystem')">New ecosystem</button></div></div>
      <div v-if="!ecosystems.length" class="vue-empty">No ecosystems in this project yet.</div>
      <RouterLink v-for="ecosystem in ecosystems" :key="ecosystem.name" class="project-item" :to="{ path: '/ecosystem-edit', query: { ecosystem: ecosystem.name, workspace: projectName, projectId: projectName, branchId: branchId } }"><code class="project-feature-name">{{ ecosystem.name }}</code><span class="project-badge">units: {{ units(ecosystem) }}</span><span class="project-item-end vue-meta">ecosystems/{{ ecosystem.name }}/{{ ecosystem.name }}.json</span></RouterLink>
    </section>
    <div v-if="runMessage" class="project-plan-run" style="margin:12px 0 0">{{ runMessage }}</div>
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>project files</span><span class="footer-spacer"></span><span class="mono">project</span></footer>
  </div>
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
import { useProjectBranch } from '../composables/useProjectBranch'
const route = useRoute()
const router = useRouter()
const projectName = computed(() => String(route.query.projectId || ''))
const { branchId, isMain } = useProjectBranch(projectName)
const projectTitle = computed(() => project.value?.name || projectName.value)
function visiblePath(path: string) {
  const prefix = `/${projectName.value}/`
  if (!path.startsWith(prefix)) return false
  return !path.slice(prefix.length).split('/').some((part) => part.startsWith('.'))
}
const projects = ref<Project[]>([])
const features = ref<FeatureSummary[]>([])
const plans = ref<PlanSummary[]>([])
const ecosystems = ref<EcosystemSummary[]>([])
const error = ref('')
const runMessage = ref('')
const project = computed(() => projects.value.find((item) => item.id === projectName.value) || null)
function steps(feature: FeatureSummary) { return (feature.scenarios || []).reduce((total, scenario) => total + Number(scenario.steps || 0), 0) }
function units(ecosystem: EcosystemSummary) { return Object.values(ecosystem.tags || {}).reduce((total, value) => total + Number(value || 0), 0) }
async function load() {
  if (!branchId.value) return
  showPlanPanel({ project: projectName.value, open: false })
  try {
    const q = `branchId=${encodeURIComponent(branchId.value)}`
    const [p, f, pl, e] = await Promise.all([api<Project[]>('/api/projects'), api<FeatureSummary[]>(`/tests-api/api/feature/catalog?${q}`), api<PlanSummary[]>(`/tests-api/api/feature/plan/plans?${q}`), api<EcosystemSummary[]>(`/launcher-api/api/ecosystems?${q}`)])
    projects.value = p
    features.value = f.filter((item) => visiblePath(String(item.featureId || '')))
    plans.value = pl.filter((item) => visiblePath(String(item.planId || '')))
    ecosystems.value = e.filter((item) => item.ecosystemId === `/${projectName.value}/ecosystems/${item.name}/${item.name}.json`)
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
function openPlanPanel(path: string) { showPlanPanel({ project: projectName.value, onlyPlan: path, focusPlan: path, open: true, unfold: true }) }
async function createItem(kind: 'feature' | 'plan' | 'ecosystem') {
  const raw = window.prompt(`New ${kind} name`, '')
  const name = (raw || '').trim().toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '')
  if (!name) return
  const root = projectName.value
  try {
    if (kind === 'feature') {
      await api(`/tests-api/api/feature/source?branchId=${encodeURIComponent(branchId.value)}`, jsonRequest({ featureId: `/${root}/tests/features/${name}.rfl`, content: `Feature: ${name}\n\n  ${name} feature.\n` }))
      router.push({ path: '/feature-edit', query: { featureId: `/${root}/tests/features/${name}.rfl`, projectId: projectName.value, branchId: branchId.value } })
    } else if (kind === 'plan') {
      await api(`/tests-api/api/feature/plan/source?branchId=${encodeURIComponent(branchId.value)}`, jsonRequest({ planId: `/${root}/tests/plans/${name}.yaml`, content: `name: ${name}\ndisplayName: ${name}\nfeatures: []\n` }))
      router.push({ path: '/plan-edit', query: { planId: `/${root}/tests/plans/${name}.yaml`, projectId: projectName.value, branchId: branchId.value } })
    } else {
      await api(`/launcher-api/api/ecosystems/source?branchId=${encodeURIComponent(branchId.value)}`, jsonRequest({ ecosystemId: `/${root}/ecosystems/${name}/${name}.json`, content: JSON.stringify({ name, version: '1.0.0' }, null, 2) + '\n' }))
      router.push({ path: '/ecosystem-edit', query: { ecosystem: name, workspace: root, projectId: projectName.value, branchId: branchId.value } })
    }
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function runPlan(path: string) {
  if (!path) return
  runMessage.value = 'Starting plan…'
  try {
    await startPlan(path, branchId.value)
    openPlanPanel(path)
    runMessage.value = ''
  } catch (e) { runMessage.value = `Could not start plan: ${e instanceof Error ? e.message : e}` }
}
onMounted(load)
watch(() => [projectName.value, branchId.value], load)
</script>
