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
  <SourceEditor v-if="!loadError" :title="title" :path="displayPath" :content="content" :status="status" :busy="busy" mode="RADAR FEATURE" hint="Feature source · edit and save" footer="feature source" @update:content="content = $event" @save="save">
    <template #runbar><RunBar mode="feature" :feature="featurePath" :project="project" :show-panel="false" @started="openPlanPanel" /></template>
    <div v-if="message" class="page-error">{{ message }}</div>
  </SourceEditor>
  <div v-else class="content"><div class="page-error">{{ loadError }}</div></div>
  <PlanRunMenu :key="featurePath" :project="project" :include-temporary="true" :reveal="planPanelReveal" :focus-plan="planPanelFocus" />
</template>
<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import SourceEditor from '../components/SourceEditor.vue'
import RunBar from '../components/RunBar.vue'
import PlanRunMenu from '../components/PlanRunMenu.vue'
import { getFeatureSource, saveFeatureSource } from '../api/catalog'
const route = useRoute()
const featurePath = computed(() => String(route.query.feature || ''))
const project = computed(() => String(route.query.project || ''))
const content = ref('')
const status = ref('loading…')
const busy = ref(false)
const message = ref('')
const loadError = ref('')
const planPanelReveal = ref(0)
const planPanelFocus = ref('')
const title = computed(() => {
  const match = content.value.match(/^\s*Feature:\s*(.+)$/m)
  return match ? match[1].trim() : (featurePath.value.split('/').pop() || 'Feature').replace(/\.rfl$/, '')
})
const displayPath = computed(() => featurePath.value)
async function load() {
  loadError.value = ''
  try { const data = await getFeatureSource(featurePath.value); content.value = data.content || ''; status.value = 'saved' }
  catch (e) { loadError.value = e instanceof Error ? e.message : String(e) }
}
async function save() {
  busy.value = true; message.value = ''
  try { await saveFeatureSource(featurePath.value, content.value); status.value = 'saved' }
  catch (e) { message.value = `Could not save feature: ${e instanceof Error ? e.message : e}` }
  finally { busy.value = false }
}
function openPlanPanel(path: string) { planPanelFocus.value = path; planPanelReveal.value += 1 }
onMounted(load)
watch([featurePath, project], load)
</script>
