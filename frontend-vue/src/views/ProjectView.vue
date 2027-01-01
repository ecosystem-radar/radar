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
  <div class="content project-page project-page--workbench">
    <RunBar mode="plan" :project="projectName" variant="toolbar" />
    <section class="project-heading project-heading--workbench">
      <div class="project-heading-main">
        <span class="project-heading-icon"><AppIcon name="boxes" :size="22" /></span>
        <div class="project-heading-copy">
          <div class="project-title-row">
            <h1>{{ projectTitle }}</h1>
            <span v-if="current" class="project-context-pill project-context-pill--branch" :class="{ 'is-readonly': !writable }">
              {{ current.name }}<span v-if="!writable" class="project-context-muted">read-only</span>
            </span>
            <span v-if="project?.integrationType === 'gitlab'" class="project-context-pill is-gitlab">GitLab</span>
          </div>
          <p>{{ projectSubtitle }}</p>
        </div>
      </div>
      <div class="project-heading-actions">
        <a v-if="gitlabWebUrl" class="btn btn-ghost project-heading-button" :href="gitlabWebUrl" target="_blank" rel="noopener"><AppIcon name="arrow-right" :size="13" /><span>Open in GitLab</span></a>
        <RouterLink v-if="project?.integrationType === 'gitlab'" class="btn btn-ghost project-heading-button" :to="{ path: '/project-pipelines', query: { projectId: projectName, branchId: branchId } }"><AppIcon name="engine" :size="13" /><span>Pipelines</span></RouterLink>
        <RouterLink v-if="project?.integrationType !== 'gitlab'" class="btn btn-ghost project-heading-button" :to="{ path: '/project-settings', query: { projectId: projectName, branchId: branchId } }"><AppIcon name="settings" :size="13" /><span>Settings</span></RouterLink>
        <RouterLink v-if="project?.integrationType !== 'gitlab'" class="btn btn-ghost project-heading-button" :to="{ path: '/project-cicd', query: { projectId: projectName, branchId: branchId } }"><AppIcon name="engine" :size="13" /><span>CI/CD</span></RouterLink>
      </div>
    </section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <section class="project-facts" aria-label="Project information">
      <span class="project-fact"><AppIcon name="ecosystem" :size="13" /><span>Ecosystems</span><strong>{{ ecosystems.length }}</strong></span>
      <span class="project-fact"><AppIcon name="file-play" :size="13" /><span>Plans</span><strong>{{ plans.length }}</strong></span>
      <span class="project-fact"><AppIcon name="scroll" :size="13" /><span>Features</span><strong>{{ features.length }}</strong></span>
      <span class="project-fact"><AppIcon name="hard-drive" :size="13" /><span>Storage</span><strong>{{ formatSize(project?.sizeBytes) || 'n/a' }}</strong></span>
    </section>
    <div class="project-overview project-overview--single">
      <div class="project-overview-main">
        <section class="panel project-runs-panel">
          <PlanRunMenu :project="projectName" :include-temporary="true" embedded />
        </section>
        <section class="panel project-description-panel">
          <div class="project-description-head">
            <span class="project-description-file"><AppIcon name="article" :size="13" /><span>README.md</span></span>
            <span v-if="current && !writable" class="project-readonly-chip" :title="readonlyMessage">read-only</span>
            <span v-else-if="!descriptionActionDisabled" class="project-description-edit" role="link" tabindex="0" @click="editDescription" @keydown.enter.prevent="editDescription">{{ descriptionActionLabel }}</span>
          </div>
          <div class="project-description-body">
            <div v-if="hasReadme" class="project-description-readme" v-html="projectDescriptionHtml"></div>
            <div v-else class="project-about-empty">
              <h2>No README on this branch</h2>
              <p v-if="current && !writable">This branch is read-only. Add README.md from a writable branch, or edit it in GitLab.</p>
              <p v-else>Add a README to describe the project for the team.</p>
              <div class="project-about-actions">
                <button v-if="!descriptionActionDisabled" class="btn btn-primary" type="button" @click="editDescription">Add README</button>
                <a v-if="gitlabWebUrl" class="btn btn-ghost" :href="gitlabWebUrl" target="_blank" rel="noopener"><AppIcon name="arrow-right" :size="12" /><span>Open in GitLab</span></a>
              </div>
            </div>
          </div>
        </section>
      </div>
    </div>
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>project overview</span><span class="footer-spacer"></span><span class="mono">project</span></footer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import PlanRunMenu from '../components/PlanRunMenu.vue'
import RunBar from '../components/RunBar.vue'
import { api, formatSize } from '../api/client'
import { createProjectResourceFile, getProjectResource } from '../api/catalog'
import { renderMarkdown } from '../ui/markdown'
import type { EcosystemSummary, Feature, Plan, Project } from '../api/types'
import { useProjectBranch } from '../composables/useProjectBranch'
const route = useRoute()
const router = useRouter()
const projectName = computed(() => String(route.query.projectId || ''))
const { branchId, writable, readonlyMessage, current } = useProjectBranch(projectName)
const projects = ref<Project[]>([])
const features = ref<Feature[]>([])
const plans = ref<Plan[]>([])
const ecosystems = ref<EcosystemSummary[]>([])
const error = ref('')
const readmeContent = ref('')
const hasReadme = ref(false)
const gitlabWebUrl = ref('')
const project = computed(() => projects.value.find((item) => item.id === projectName.value) || null)
const projectTitle = computed(() => project.value?.name || projectName.value)
const projectSubtitle = computed(() => {
  if (!project.value) return 'Project workspace'
  return project.value.integrationType === 'gitlab' ? 'GitLab repository' : 'Local repository'
})
const projectDescriptionHtml = computed(() => hasReadme.value ? renderMarkdown(readmeContent.value) : '')
const descriptionActionLabel = computed(() => hasReadme.value ? 'edit file' : 'add file')
const descriptionActionDisabled = computed(() => !branchId.value || (!hasReadme.value && !writable.value))
function repositoryWebUrl(value?: string) {
  if (!value) return ''
  try {
    const url = new URL(value)
    url.username = ''
    url.password = ''
    url.pathname = url.pathname.replace(/\.git$/, '')
    url.search = ''
    url.hash = ''
    return url.toString().replace(/\/$/, '')
  } catch {
    return ''
  }
}

async function loadGitLabLink() {
  gitlabWebUrl.value = ''
  if (!projectName.value) return
  try {
    const settings = await api<{ integrationType?: string; gitUrl?: string }>(`/api/projects/${encodeURIComponent(projectName.value)}/settings`)
    if (settings.integrationType === 'gitlab') gitlabWebUrl.value = repositoryWebUrl(settings.gitUrl)
  } catch {
    // The overview remains usable when project settings are unavailable.
  }
}

function visiblePath(path: string) {
  const prefix = `/${projectName.value}/`
  if (!path.startsWith(prefix)) return false
  return !path.slice(prefix.length).split('/').some((part) => part.startsWith('.'))
}
async function loadReadme() {
  readmeContent.value = ''
  hasReadme.value = false
  if (!branchId.value) return
  try {
    const file = await getProjectResource(`/${projectName.value}/README.md`, branchId.value)
    readmeContent.value = file.content || ''
    hasReadme.value = true
  } catch {
    readmeContent.value = ''
  }
}
async function editDescription() {
  if (descriptionActionDisabled.value) return
  const resourceId = `/${projectName.value}/README.md`
  if (!hasReadme.value) {
    try {
      await createProjectResourceFile(resourceId, branchId.value, `# ${projectTitle.value}\n`)
    } catch (cause) {
      error.value = cause instanceof Error ? cause.message : String(cause)
      return
    }
  }
  await router.push({ path: '/resource-edit', query: { resourceId, projectId: projectName.value, branchId: branchId.value } })
}
async function load() {
  if (!branchId.value) return
  error.value = ''
  void loadGitLabLink()
  void loadReadme()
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
