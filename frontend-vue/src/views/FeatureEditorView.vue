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
  <SourceEditor v-if="!loadError" :title="title" :path="displayPath" :content="content" :status="status" :busy="busy" :readonly="isMain" mode="RADAR FEATURE" hint="Feature source · edit and save" footer="feature source" @update:content="content = $event" @save="save">
    <template #runbar><RunBar mode="feature" :feature-id="featurePath" :project="project" /></template>
    <div v-if="message" class="page-error">{{ message }}</div>
  </SourceEditor>
  <div v-else class="content"><div class="page-error">{{ loadError }}</div></div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import SourceEditor from '../components/SourceEditor.vue'
import RunBar from '../components/RunBar.vue'
import { getFeatureSource, saveFeatureSource } from '../api/catalog'
import { showPlanPanel } from '../ui/planPanel'
import { projectRelativePath } from '../api/display'
import { useProjectBranch } from '../composables/useProjectBranch'
const route = useRoute()
const featurePath = computed(() => String(route.query.featureId || ''))
const project = computed(() => String(route.query.projectId || featurePath.value.split('/').filter(Boolean)[0] || ''))
const { branchId, isMain } = useProjectBranch(computed(() => project.value || route.query.projectId as string || ''))
const content = ref('')
const status = ref('loading…')
const busy = ref(false)
const message = ref('')
const loadError = ref('')
const temporaryPlanPath = computed(() => {
  const parts = featurePath.value.split('/').filter(Boolean)
  const file = parts[parts.length - 1] || ''
  const projectId = parts[0] || ''
  const name = file.replace(/\.rfl$/, '').replace(/[^A-Za-z0-9._-]+/g, '-')
  return projectId ? `/${projectId}/tests/plans/tmp/${name}-tmp-plan.yaml` : ''
})
const temporaryPlanName = computed(() => temporaryPlanPath.value.split('/').pop()?.replace(/\.yaml$/, '') || '')
const title = computed(() => {
  const match = content.value.match(/^\s*Feature:\s*(.+)$/m)
  return match ? match[1].trim() : (featurePath.value.split('/').pop() || 'Feature').replace(/\.rfl$/, '')
})
const displayPath = computed(() => projectRelativePath(featurePath.value, project.value))
async function load() {
  loadError.value = ''
  if (!branchId.value) return
  try { const data = await getFeatureSource(featurePath.value, branchId.value); content.value = data.content || ''; status.value = isMain.value ? 'read-only (main)' : 'saved' }
  catch (e) { loadError.value = e instanceof Error ? e.message : String(e) }
}
async function save() {
  if (isMain.value) { message.value = 'The main branch is read-only. Create a branch first.'; return }
  busy.value = true; message.value = ''
  try { await saveFeatureSource(featurePath.value, content.value, branchId.value); status.value = 'saved' }
  catch (e) { message.value = `Could not save feature: ${e instanceof Error ? e.message : e}` }
  finally { busy.value = false }
}
function configurePlanPanel() {
  if (String(route.query.from || '') === 'plan') return
  showPlanPanel({ project: project.value, onlyPlan: temporaryPlanPath.value, onlyPlanName: temporaryPlanName.value, includeTemporary: true, focusPlan: temporaryPlanPath.value, open: false })
}
onMounted(() => { configurePlanPanel(); void load() })
watch([featurePath, project, branchId], () => { configurePlanPanel(); void load() })
</script>
