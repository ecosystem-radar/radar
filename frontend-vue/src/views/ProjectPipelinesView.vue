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
    <section class="project-heading">
      <div class="project-heading-main">
        <span class="project-heading-icon"><AppIcon name="engine" :size="22" /></span>
        <div>
          <h1>Pipelines</h1>
          <p>{{ projectTitle }} · CI builds for all branches</p>
        </div>
      </div>
      <div class="project-heading-actions">
        <RouterLink class="btn btn-ghost project-heading-button" :to="{ path: '/project', query: { projectId: projectId, branchId: String(route.query.branchId || ''), showProject: '1' } }"><AppIcon name="arrow" :size="13" /><span>Project</span></RouterLink>
      </div>
    </section>
    <div v-if="error || branchError" class="page-error">{{ error || branchError }}</div>
    <ProjectCiBuildsPanel :project-id="projectId" :branches="branches" @open="openBranch" @deleted="reloadBranches" />
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>project pipelines</span><span class="footer-spacer"></span><span class="mono">ci builds</span></footer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import ProjectCiBuildsPanel from '../components/ProjectCiBuildsPanel.vue'
import { getProjects } from '../api/catalog'
import type { Project, ProjectBranch } from '../api/types'
import { useProjectBranch } from '../composables/useProjectBranch'

const route = useRoute()
const router = useRouter()
const projectId = computed(() => String(route.query.projectId || ''))
const { branches, error: branchError, load: reloadBranches } = useProjectBranch(projectId)
const projects = ref<Project[]>([])
const error = ref('')
const projectTitle = computed(() => projects.value.find((item) => item.id === projectId.value)?.name || projectId.value)

function openBranch(branch: ProjectBranch) {
  void router.push({ path: '/project', query: { projectId: projectId.value, branchId: branch.id, showProject: '1' } })
}

onMounted(async () => {
  try {
    projects.value = await getProjects()
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
  }
})
</script>
