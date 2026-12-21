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
    <section class="project-heading">
      <div class="project-heading-main">
        <span class="project-heading-icon"><AppIcon name="boxes" :size="22" /></span>
        <div>
          <h1>{{ projectTitle }}</h1>
          <p>{{ projectSubtitle }}</p>
        </div>
      </div>
      <div class="project-heading-actions">
        <RouterLink class="btn btn-ghost project-heading-button" :to="{ path: '/project-settings', query: { projectId: projectName, branchId: branchId } }"><AppIcon name="settings" :size="13" /><span>Settings</span></RouterLink>
        <RouterLink class="btn btn-ghost project-heading-button" :to="{ path: '/project-cicd', query: { projectId: projectName, branchId: branchId } }"><AppIcon name="engine" :size="13" /><span>CI/CD</span></RouterLink>
      </div>
    </section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <div class="project-overview">
      <div class="project-overview-main">
        <section class="panel project-runs-panel">
          <PlanRunMenu :project="projectName" :include-temporary="true" embedded />
        </section>
        <section class="panel project-description-panel">
          <div class="project-description-head">
            <span class="project-description-file"><AppIcon name="article" :size="13" /><span>Project description</span></span>
            <span class="soft-pill">overview</span>
          </div>
          <div class="project-description-body">
            <h2>{{ projectTitle }}</h2>
            <p>{{ project?.description || 'No project description yet.' }}</p>
          </div>
        </section>
      </div>
      <aside class="panel project-stats-panel" aria-label="Project information">
        <div class="project-stats-head">Project information</div>
        <div class="project-stats-divider" aria-hidden="true"></div>
        <div class="project-stat-row is-ecosystems">
          <span class="project-stat-label"><AppIcon name="ecosystem" :size="13" class="project-stat-icon" /><span>Ecosystems</span></span>
          <strong class="project-stat-value">{{ ecosystems.length }}</strong>
        </div>
        <div class="project-stat-row is-plans">
          <span class="project-stat-label"><AppIcon name="file-play" :size="13" class="project-stat-icon" /><span>Plans</span></span>
          <strong class="project-stat-value">{{ plans.length }}</strong>
        </div>
        <div class="project-stat-row is-features">
          <span class="project-stat-label"><AppIcon name="scroll" :size="13" class="project-stat-icon" /><span>Features</span></span>
          <strong class="project-stat-value">{{ features.length }}</strong>
        </div>
        <div class="project-stat-row is-storage">
          <span class="project-stat-label"><AppIcon name="hard-drive" :size="13" class="project-stat-icon" /><span>Project storage</span></span>
          <strong class="project-stat-value">{{ formatSize(project?.sizeBytes) || '—' }}</strong>
        </div>
      </aside>
    </div>
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>project overview</span><span class="footer-spacer"></span><span class="mono">project</span></footer>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import PlanRunMenu from '../components/PlanRunMenu.vue'
import RunBar from '../components/RunBar.vue'
import { api, formatSize } from '../api/client'
import type { EcosystemSummary, Feature, Plan, Project } from '../api/types'
import { useProjectBranch } from '../composables/useProjectBranch'
const route = useRoute()
const projectName = computed(() => String(route.query.projectId || ''))
const { branchId } = useProjectBranch(projectName)
const projects = ref<Project[]>([])
const features = ref<Feature[]>([])
const plans = ref<Plan[]>([])
const ecosystems = ref<EcosystemSummary[]>([])
const error = ref('')
const project = computed(() => projects.value.find((item) => item.id === projectName.value) || null)
const projectTitle = computed(() => project.value?.name || projectName.value)
const projectSubtitle = computed(() => {
  if (!project.value) return 'Project workspace'
  return project.value.integrationType === 'gitlab' ? 'GitLab repository' : 'Local repository'
})
function visiblePath(path: string) {
  const prefix = `/${projectName.value}/`
  if (!path.startsWith(prefix)) return false
  return !path.slice(prefix.length).split('/').some((part) => part.startsWith('.'))
}
async function load() {
  if (!branchId.value) return
  error.value = ''
  try {
    const q = `branchId=${encodeURIComponent(branchId.value)}`
    const [p, f, pl, e] = await Promise.all([api<Project[]>('/api/projects'), api<Feature[]>(`/tests-api/api/feature/catalog?${q}`), api<Plan[]>(`/tests-api/api/feature/plan/plans?${q}`), api<EcosystemSummary[]>(`/launcher-api/api/ecosystems?${q}`)])
    projects.value = p
    features.value = f.filter((item) => visiblePath(String(item.featureId || '')))
    plans.value = pl.filter((item) => visiblePath(String(item.planId || '')))
    ecosystems.value = e.filter((item) => item.ecosystemId.startsWith(`/${projectName.value}/ecosystems/definitions/`))
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
onMounted(load)
watch(() => [projectName.value, branchId.value], load)
</script>
