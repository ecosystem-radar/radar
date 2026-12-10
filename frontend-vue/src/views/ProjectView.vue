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
  <div class="content">
    <section class="project-heading"><div><h1>{{ projectName }}</h1><p>{{ project?.folderPath || '/projects/' + projectName }}</p></div><div class="project-heading-meta"><span class="soft-pill">{{ project?.builtIn ? 'built-in project' : project?.integrationType || 'project' }}</span></div></section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <section class="panel project-section" style="margin-bottom:14px">
      <div class="project-section-head"><div><div class="eyebrow">PROJECT FILES</div><h2>Open a file</h2></div><RouterLink class="btn btn-ghost" :to="{ path: '/project-settings', query: { project: projectName } }">Settings</RouterLink></div>
      <div class="vue-empty">Use the project tree on the left to open features, plans, ecosystems and resources.</div>
    </section>
    <section class="panel project-section" style="margin-bottom:14px">
      <div class="project-section-head"><div><div class="eyebrow">PLANS</div><h2>Plans</h2></div><span class="soft-pill">{{ plans.length }}</span></div>
      <div v-if="!plans.length" class="vue-empty">No plans in this project yet.</div>
      <div v-for="plan in plans" :key="plan.path || plan.plan" class="project-item">
        <code class="project-plan-name">{{ plan.displayName || plan.name || plan.path }}</code><span class="project-badge">features: {{ plan.features?.length || 0 }}</span>
        <span class="project-item-end"><RouterLink class="vue-meta" :to="{ path: '/plan-edit', query: { plan: plan.path || plan.plan, project: projectName } }">{{ plan.path || plan.plan }}</RouterLink><button class="project-run-play" type="button" title="Run plan" @click="runPlan(plan.path || plan.plan || '')"><AppIcon name="play" :size="11" /></button></span>
      </div>
    </section>
    <section class="panel project-section" style="margin-bottom:14px">
      <div class="project-section-head"><div><div class="eyebrow">FEATURES</div><h2>Features</h2></div><span class="soft-pill">{{ features.length }}</span></div>
      <div v-if="!features.length" class="vue-empty">No features in this project yet.</div>
      <RouterLink v-for="feature in features" :key="feature.feature" class="project-item" :to="{ path: '/feature-edit', query: { feature: feature.feature, project: projectName } }"><code class="project-feature-name">{{ feature.name || feature.feature }}</code><span class="project-badge">steps: {{ steps(feature) }}</span><span class="project-item-end vue-meta">{{ feature.feature }}</span></RouterLink>
    </section>
    <section class="panel project-section">
      <div class="project-section-head"><div><div class="eyebrow">ECOSYSTEMS</div><h2>Ecosystems</h2></div><span class="soft-pill">{{ ecosystems.length }}</span></div>
      <div v-if="!ecosystems.length" class="vue-empty">No ecosystems in this project yet.</div>
      <RouterLink v-for="ecosystem in ecosystems" :key="ecosystem.name" class="project-item" :to="{ path: '/ecosystem-edit', query: { ecosystem: ecosystem.name, workspace: projectName, project: projectName } }"><code class="project-feature-name">{{ ecosystem.name }}</code><span class="project-badge">units: {{ units(ecosystem) }}</span><span class="project-item-end vue-meta">{{ projectName }}/ecosystems/{{ ecosystem.name }}/{{ ecosystem.name }}.json</span></RouterLink>
    </section>
    <div v-if="runMessage" class="project-plan-run" style="margin:12px 0 0">{{ runMessage }}</div>
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>project files</span><span class="footer-spacer"></span><span class="mono">project</span></footer>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { api } from '../api/client'
import type { EcosystemSummary, FeatureSummary, PlanSummary, Project } from '../api/types'
const route = useRoute()
const projectName = computed(() => String(route.query.project || ''))
const projects = ref<Project[]>([])
const features = ref<FeatureSummary[]>([])
const plans = ref<PlanSummary[]>([])
const ecosystems = ref<EcosystemSummary[]>([])
const error = ref('')
const runMessage = ref('')
const project = computed(() => projects.value.find((item) => (item.projectId || item.name) === projectName.value) || null)
function steps(feature: FeatureSummary) { return (feature.scenarios || []).reduce((total, scenario) => total + Number(scenario.steps || 0), 0) }
function units(ecosystem: EcosystemSummary) { return Object.values(ecosystem.tags || {}).reduce((total, value) => total + Number(value || 0), 0) }
async function load() {
  try {
    const [p, f, pl, e] = await Promise.all([api<Project[]>('/api/projects'), api<FeatureSummary[]>('/tests-api/api/feature/catalog'), api<PlanSummary[]>('/tests-api/api/feature/plan/plans'), api<EcosystemSummary[]>('/launcher-api/api/ecosystems')])
    projects.value = p
    features.value = f.filter((item) => String(item.feature || '').startsWith(`${projectName.value}/`))
    plans.value = pl.filter((item) => (item.projectId || String(item.path || item.plan || '').split('/')[0]) === projectName.value)
    ecosystems.value = e.filter((item) => item.projectId === projectName.value)
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function runPlan(path: string) {
  if (!path) return
  runMessage.value = 'Starting plan…'
  try { await api(`/tests-api/api/feature/plan/start?plan=${encodeURIComponent(path)}`, { method: 'POST' }); runMessage.value = 'Plan started.' } catch (e) { runMessage.value = `Could not start plan: ${e instanceof Error ? e.message : e}` }
}
onMounted(load)
</script>
