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
  <div class="content vue-tree-page">
    <slot name="runbar" />
    <section class="panel editor-panel">
      <div class="editor-toolbar"><div class="editor-toolbar-left"><span class="editor-mode">{{ mode }}</span><span class="editor-hint">{{ fileName }}</span></div><div class="editor-toolbar-right"><span class="editor-status">{{ status }}</span><span class="editor-save-wrap"><button class="btn btn-ghost editor-save" :class="{ 'is-disabled': busy || readonly }" type="button" :disabled="busy" :aria-disabled="busy || readonly" @click="requestSave"><AppIcon name="save" :size="12" /><span>{{ busy ? 'Saving…' : 'Save' }}</span></button><SaveBranchHint :open="showSaveHint" @close="showSaveHint = false" /></span></div></div>
      <div class="vue-source-body"><CodeEditor v-model="model" :path="path" :readonly="readonly" /></div>
      <div v-if="error" class="editor-error">{{ error }}</div>
    </section>
    <slot />
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>{{ footer }}</span><span class="footer-spacer"></span><span class="mono">editor</span></footer>
  </div>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'
import CodeEditor from './CodeEditor.vue'
import SaveBranchHint from './SaveBranchHint.vue'
const props = withDefaults(defineProps<{ title: string; path: string; content: string; mode?: string; status?: string; footer?: string; busy?: boolean; readonly?: boolean; error?: string }>(), { mode: 'SOURCE', status: '', footer: 'source editor', busy: false, readonly: false, error: '' })
const emit = defineEmits<{ 'update:content': [value: string]; save: [] }>()
const model = computed({ get: () => props.content, set: (value: string) => emit('update:content', value) })
const fileName = computed(() => props.path.split('/').filter(Boolean).pop() || props.path)
const showSaveHint = ref(false)
function requestSave() {
  if (props.readonly) { showSaveHint.value = true; return }
  if (!props.busy) emit('save')
}
watch(() => props.readonly, (readonly) => { if (!readonly) showSaveHint.value = false })
</script>
