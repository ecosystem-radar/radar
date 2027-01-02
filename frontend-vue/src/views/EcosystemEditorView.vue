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
  <SourceEditor v-if="!loadError" :title="title" :path="displayPath" :content="content" :status="status" :readonly="!writable" mode="JSON" footer="ecosystem source" @update:content="content = $event">
    <template #runbar><RunBar mode="plan" :project="project" :file-name="fileName" :saving="busy" :save-readonly="!writable" :saved-token="savedToken" @save="save" /></template>
    <div v-if="message" class="page-error">{{ message }}</div>
  </SourceEditor>
  <div v-else class="content"><div class="page-error">{{ loadError }}</div></div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import SourceEditor from '../components/SourceEditor.vue'
import RunBar from '../components/RunBar.vue'
import { getEcosystemSource, saveEcosystemSource } from '../api/catalog'
import { projectRelativePath } from '../api/display'
import { useProjectBranch } from '../composables/useProjectBranch'
const route = useRoute()
const project = computed(() => String(route.query.projectId || route.query.workspace || ''))
const workspace = computed(() => String(route.query.workspace || route.query.projectId || ''))
const { branchId, writable, readonlyLabel, readonlyMessage } = useProjectBranch(computed(() => project.value || workspace.value))
const ecosystemId = computed(() => {
  const explicit = String(route.query.ecosystemId || '')
  if (explicit) return explicit
  const legacy = String(route.query.ecosystem || '')
  return legacy ? `/${workspace.value}/ecosystems/definitions/${legacy}.json` : ''
})
const ecosystem = computed(() => ecosystemId.value.split('/').pop()?.replace(/\.json$/, '') || '')
const displayName = ref('')
const content = ref('')
const status = ref('loading…')
const busy = ref(false)
const savedToken = ref(0)
const message = ref('')
const loadError = ref('')
const title = computed(() => displayName.value || ecosystem.value || 'Ecosystem')
const displayPath = computed(() => projectRelativePath(ecosystemId.value, project.value))
const fileName = computed(() => ecosystemId.value.split('/').filter(Boolean).pop() || '')
async function load() {
  loadError.value = ''
  if (!branchId.value) return
  try { const data = await getEcosystemSource(ecosystemId.value, branchId.value); displayName.value = data.name || ''; content.value = data.content || ''; status.value = writable.value ? 'saved' : readonlyLabel.value }
  catch (e) { loadError.value = e instanceof Error ? e.message : String(e) }
}
async function save() {
  if (!writable.value) { message.value = readonlyMessage.value; return }
  busy.value = true; message.value = ''
  try { const data = await saveEcosystemSource(ecosystemId.value, content.value, branchId.value); displayName.value = data.name || displayName.value; status.value = 'saved'; savedToken.value += 1 }
  catch (e) { message.value = `Could not save ecosystem: ${e instanceof Error ? e.message : e}` }
  finally { busy.value = false }
}
onMounted(load)
watch([ecosystemId, workspace, branchId], load)
</script>
