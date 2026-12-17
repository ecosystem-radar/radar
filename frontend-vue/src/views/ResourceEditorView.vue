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
  <div class="content resource-editor-page">
    <RunBar mode="plan" :project="project" />
    <section v-if="!error" class="panel resource-file-panel">
      <div class="resource-file-toolbar"><div class="resource-file-toolbar-left"><span class="resource-file-kind">{{ kind || 'FILE' }}</span><span class="resource-file-status">{{ status }}</span></div><div class="resource-file-toolbar-right"><span class="resource-meta">{{ size }}</span><button class="btn btn-primary" type="button" :disabled="busy || !editable || isMain" @click="save"><AppIcon name="save" :size="12" /><span>Save</span></button></div></div>
      <div class="resource-file-body"><textarea v-model="content" class="resource-file-text" spellcheck="false" :disabled="!editable || isMain" :placeholder="editable ? '' : 'Preview is not available for this file.'"></textarea></div>
      <div class="resource-file-note" :class="{ 'is-warn': !editable }">{{ note }}</div>
    </section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>project resource</span><span class="footer-spacer"></span><span class="mono">resource editor</span></footer>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import RunBar from '../components/RunBar.vue'
import { api, formatSize } from '../api/client'
import { getEcosystemResource, getTestResource, saveEcosystemResource, saveTestResource } from '../api/catalog'
import type { ResourceFile } from '../api/types'
import { useProjectBranch } from '../composables/useProjectBranch'
const route = useRoute()
const queryProject = computed(() => String(route.query.projectId || ''))
const resourceId = computed(() => {
  const explicit = String(route.query.resourceId || '')
  if (explicit) return explicit
  const scope = String(route.query.scope || 'test') === 'ecosystem' ? 'ecosystems' : 'tests'
  return queryProject.value ? `/${queryProject.value}/${scope}/resources/${String(route.query.path || '')}` : ''
})
const project = computed(() => resourceId.value.split('/').filter(Boolean)[0] || queryProject.value)
const { branchId, isMain } = useProjectBranch(project)
const workspace = computed(() => project.value)
const scope = computed(() => resourceId.value.includes('/ecosystems/resources/') ? 'ecosystem' : 'test')
const resourcePath = computed(() => {
  for (const prefix of ['/ecosystems/resources/', '/tests/resources/']) {
    const index = resourceId.value.indexOf(prefix)
    if (index >= 0) return resourceId.value.slice(index + prefix.length)
  }
  return ''
})
const content = ref('')
const file = ref<ResourceFile | null>(null)
const status = ref('loading…')
const note = ref('Loading file…')
const error = ref('')
const busy = ref(false)
const kind = computed(() => file.value?.kind || '')
const size = computed(() => formatSize(file.value?.size))
const editable = computed(() => Boolean(file.value?.editable) && !isMain.value)
async function load() {
  error.value = ''
  try {
    if (!branchId.value) return
    file.value = scope.value === 'ecosystem' ? await getEcosystemResource(resourceId.value, branchId.value) : await getTestResource(resourceId.value, branchId.value)
    content.value = file.value.content || ''
    status.value = file.value.editable ? 'editable' : 'read-only'
    note.value = file.value.editable ? `${file.value.kind} · ${formatSize(file.value.size)} · edit and save` : `Preview is not available for ${file.value.kind || 'this file'}.`
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function save() {
  busy.value = true; note.value = 'saving…'
  try {
    if (!branchId.value) return
    file.value = scope.value === 'ecosystem' ? await getEcosystemResource(resourceId.value, branchId.value) : await getTestResource(resourceId.value, branchId.value)
    if (scope.value === 'ecosystem') await saveEcosystemResource(resourceId.value, content.value, branchId.value)
    else await saveTestResource(resourceId.value, content.value, branchId.value)
    await load(); note.value = 'Saved.'
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
onMounted(load)
watch([resourceId, branchId], load)
</script>
