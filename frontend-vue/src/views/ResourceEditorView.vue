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
    <section v-if="!error" class="panel editor-panel resource-file-panel">
      <div class="editor-toolbar"><div class="editor-toolbar-left"><span class="editor-mode">{{ modeLabel }}</span><span class="editor-hint">{{ fileName }}</span></div><div class="editor-toolbar-right"><span class="editor-status">{{ status }}</span><span class="editor-save-wrap"><button class="btn btn-ghost editor-save" :class="{ 'is-disabled': busy || !fileEditable }" type="button" :disabled="busy || !fileEditable" :aria-disabled="busy || !editable" @click="requestSave"><AppIcon name="save" :size="12" /><span>{{ busy ? 'Saving…' : 'Save' }}</span></button><SaveBranchHint :open="showSaveHint" @close="showSaveHint = false" /></span></div></div>
      <div v-if="fileEditable" class="vue-source-body"><CodeEditor v-model="content" :path="displayPath" :readonly="!writable" /></div>
      <div v-else class="resource-file-body"><div class="resource-file-preview">{{ note }}</div></div>
      <div v-if="fileEditable" class="resource-file-note" :class="{ 'is-warn': !editable }">{{ note }}</div>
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
import CodeEditor from '../components/CodeEditor.vue'
import SaveBranchHint from '../components/SaveBranchHint.vue'
import { formatSize } from '../api/client'
import { projectRelativePath } from '../api/display'
import { getProjectResource, saveProjectResource } from '../api/catalog'
import type { ProjectResourceFile } from '../api/types'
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
const { branchId, writable } = useProjectBranch(project)
const content = ref('')
const file = ref<ProjectResourceFile | null>(null)
const status = ref('loading…')
const note = ref('Loading file…')
const error = ref('')
const busy = ref(false)
const showSaveHint = ref(false)
const fileName = computed(() => resourceId.value.split('/').pop() || '')
const displayPath = computed(() => projectRelativePath(resourceId.value, project.value))
const modeLabel = computed(() => {
  const name = fileName.value
  const dot = name.lastIndexOf('.')
  return dot > 0 && dot < name.length - 1 ? name.slice(dot + 1).toUpperCase() : 'FILE'
})
const fileEditable = computed(() => Boolean(file.value?.editable))
const editable = computed(() => fileEditable.value && writable.value)
async function load() {
  error.value = ''
  try {
    if (!branchId.value) return
    file.value = await getProjectResource(resourceId.value, branchId.value)
    content.value = file.value.content || ''
    status.value = file.value.editable ? (writable.value ? 'saved' : 'read-only (main)') : 'read-only'
    note.value = file.value.editable
      ? `${modeLabel.value.toLowerCase()} · ${formatSize(file.value.size)} · ${writable.value ? 'edit and save' : 'read-only (main)'}`
      : `Preview is not available for ${modeLabel.value.toLowerCase()} files.`
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
function requestSave() {
  if (!writable.value && fileEditable.value) { showSaveHint.value = true; return }
  if (!busy.value && editable.value) void save()
}
async function save() {
  busy.value = true; note.value = 'saving…'
  try {
    if (!branchId.value) return
    file.value = await getProjectResource(resourceId.value, branchId.value)
    await saveProjectResource(resourceId.value, content.value, branchId.value)
    await load(); note.value = 'Saved.'
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
onMounted(load)
watch([resourceId, branchId], load)
watch(writable, (value) => { if (value) showSaveHint.value = false })
</script>
