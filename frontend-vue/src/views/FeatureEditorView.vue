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
  <SourceEditor v-if="!loadError" :title="title" :path="displayPath" :content="content" :status="status" :readonly="!writable" :line="line" mode="RADAR FEATURE" footer="feature source" @update:content="content = $event">
    <template #runbar><RunBar mode="feature" :feature-id="featurePath" :project="project" :file-name="fileName" :saving="busy" :save-readonly="!writable" :saved-token="savedToken" :temporary-plan-name="temporaryPlanName" @save="save" @update:ecosystem="selectedEcosystem = $event" /></template>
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
const line = computed(() => { const value = Number(route.query.line); return Number.isFinite(value) && value > 0 ? Math.floor(value) : 0 })
const project = computed(() => String(route.query.projectId || featurePath.value.split('/').filter(Boolean)[0] || ''))
const { branchId, writable, readonlyLabel, readonlyMessage } = useProjectBranch(computed(() => project.value || route.query.projectId as string || ''))
const content = ref('')
const status = ref('loading…')
const busy = ref(false)
const savedToken = ref(0)
const message = ref('')
const loadError = ref('')
const selectedEcosystem = ref('')
function planSlug(value: string) { return value.replace(/[^A-Za-z0-9._-]+/g, '-') }
const featureBaseName = computed(() => planSlug((featurePath.value.split('/').pop() || '').replace(/\.rfl$/, '')))
const ecosystemBaseName = computed(() => {
  const file = selectedEcosystem.value.split('/').pop() || ''
  return file ? planSlug(file.replace(/\.json$/, '')) : ''
})
const temporaryPlanPath = computed(() => {
  if (!project.value || !ecosystemBaseName.value) return ''
  const featureSlug = planSlug(projectRelativePath(featurePath.value, project.value).replace(/^tests\/features\//, ''))
  return `/${project.value}/tests/plans/tmp/${featureSlug}-${ecosystemBaseName.value}-tmp-plan.yaml`
})
const temporaryPlanName = computed(() => ecosystemBaseName.value ? `${featureBaseName.value} | ${ecosystemBaseName.value}` : '')
const title = computed(() => {
  const match = content.value.match(/^\s*Feature:\s*(.+)$/m)
  return match ? match[1].trim() : (featurePath.value.split('/').pop() || 'Feature').replace(/\.rfl$/, '')
})
const displayPath = computed(() => projectRelativePath(featurePath.value, project.value))
const fileName = computed(() => featurePath.value.split('/').filter(Boolean).pop() || '')
async function load() {
  loadError.value = ''
  if (!branchId.value) return
  try { const data = await getFeatureSource(featurePath.value, branchId.value); content.value = data.content || ''; status.value = writable.value ? 'saved' : readonlyLabel.value }
  catch (e) { loadError.value = e instanceof Error ? e.message : String(e) }
}
async function save() {
  if (!writable.value) { message.value = readonlyMessage.value; return }
  busy.value = true; message.value = ''
  try { await saveFeatureSource(featurePath.value, content.value, branchId.value); status.value = 'saved'; savedToken.value += 1 }
  catch (e) { message.value = `Could not save feature: ${e instanceof Error ? e.message : e}` }
  finally { busy.value = false }
}
function configurePlanPanel() {
  if (String(route.query.from || '') === 'plan') return
  if (!temporaryPlanPath.value) return
  showPlanPanel({ project: project.value, onlyPlan: temporaryPlanPath.value, onlyPlanName: temporaryPlanName.value, includeTemporary: true, focusPlan: temporaryPlanPath.value })
}
onMounted(() => { void load() })
watch([featurePath, project, branchId], () => { selectedEcosystem.value = ''; void load() })
watch(selectedEcosystem, () => { if (selectedEcosystem.value) configurePlanPanel() })
</script>
