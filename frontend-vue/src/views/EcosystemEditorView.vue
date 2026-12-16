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
  <SourceEditor v-if="!loadError" :title="title" :path="displayPath" :content="content" :status="status" :busy="busy" :readonly="isMain" mode="JSON" hint="Ecosystem source · edit and save" footer="ecosystem source" @update:content="content = $event" @save="save">
    <template #runbar><RunBar mode="plan" :project="project" /></template>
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
const ecosystem = computed(() => String(route.query.ecosystem || ''))
const project = computed(() => String(route.query.projectId || route.query.workspace || ''))
const workspace = computed(() => String(route.query.workspace || route.query.projectId || ''))
const { branchId, isMain } = useProjectBranch(computed(() => project.value || workspace.value))
const ecosystemId = computed(() => `/${workspace.value}/ecosystems/${ecosystem.value}/${ecosystem.value}.json`)
const content = ref('')
const status = ref('loading…')
const busy = ref(false)
const message = ref('')
const loadError = ref('')
const title = computed(() => ecosystem.value || 'Ecosystem')
const displayPath = computed(() => projectRelativePath(`/${workspace.value}/ecosystems/${ecosystem.value}/${ecosystem.value}.json`, project.value))
async function load() {
  loadError.value = ''
  if (!branchId.value) return
  try { const data = await getEcosystemSource(ecosystemId.value, branchId.value); content.value = data.content || ''; status.value = isMain.value ? 'read-only (main)' : 'saved' }
  catch (e) { loadError.value = e instanceof Error ? e.message : String(e) }
}
async function save() {
  if (isMain.value) { message.value = 'The main branch is read-only. Create a branch first.'; return }
  busy.value = true; message.value = ''
  try { await saveEcosystemSource(ecosystemId.value, content.value, branchId.value); status.value = 'saved' }
  catch (e) { message.value = `Could not save ecosystem: ${e instanceof Error ? e.message : e}` }
  finally { busy.value = false }
}
onMounted(load)
watch([ecosystem, workspace, branchId], load)
</script>
