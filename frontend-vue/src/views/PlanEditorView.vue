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
  <SourceEditor v-if="!loadError" :title="title" :path="displayPath" :content="content" :status="status" :readonly="!writable" mode="YAML" footer="plan source" @update:content="content = $event">
    <template #runbar><RunBar mode="plan" :project="project" :initial-plan="planPath" :file-name="fileName" :file-path="displayPath" :saving="busy" :save-readonly="!writable" :saved-token="savedToken" @save="save" /></template>
    <div v-if="message" class="page-error">{{ message }}</div>
  </SourceEditor>
  <div v-else class="content"><div class="page-error">{{ loadError }}</div></div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import SourceEditor from '../components/SourceEditor.vue'
import RunBar from '../components/RunBar.vue'
import { getPlanSource, savePlanSource } from '../api/catalog'
import { showPlanPanel } from '../ui/planPanel'
import { projectRelativePath } from '../api/display'
import { useProjectBranch } from '../composables/useProjectBranch'
const route = useRoute()
const planPath = computed(() => String(route.query.planId || ''))
const project = computed(() => String(route.query.projectId || planPath.value.split('/').filter(Boolean)[0] || ''))
const { branchId, writable } = useProjectBranch(project)
const content = ref('')
const status = ref('loading…')
const busy = ref(false)
const savedToken = ref(0)
const message = ref('')
const loadError = ref('')
const title = computed(() => {
  const display = content.value.match(/^\s*displayName:\s*(.+)$/m)?.[1]?.replace(/^['"]|['"]$/g, '')
  const name = content.value.match(/^\s*name:\s*(.+)$/m)?.[1]?.replace(/^['"]|['"]$/g, '')
  return display || name || planPath.value.split('/').pop() || 'Plan'
})
const displayPath = computed(() => projectRelativePath(planPath.value, project.value))
const fileName = computed(() => planPath.value.split('/').filter(Boolean).pop() || '')
async function load() {
  loadError.value = ''
  if (!branchId.value) return
  try { const data = await getPlanSource(planPath.value, branchId.value); content.value = data.content || ''; status.value = writable.value ? 'saved' : 'read-only (main)' }
  catch (e) { loadError.value = e instanceof Error ? e.message : String(e) }
}
async function save() {
  if (!writable.value) { message.value = 'The main branch is read-only. Create a branch first.'; return }
  busy.value = true; message.value = ''
  try { await savePlanSource(planPath.value, content.value, branchId.value); status.value = 'saved'; savedToken.value += 1 }
  catch (e) { message.value = `Could not save plan: ${e instanceof Error ? e.message : e}` }
  finally { busy.value = false }
}
function configurePlanPanel() { showPlanPanel({ project: project.value, onlyPlan: planPath.value, focusPlan: planPath.value, open: true }) }
onMounted(() => { configurePlanPanel(); void load() })
watch([planPath, branchId], () => { configurePlanPanel(); void load() })
</script>
