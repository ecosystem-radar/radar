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

<template><SourceEditor :title="unit" :path="path" :content="content" mode="UNIT" hint="Unit definition" footer="eco unit" readonly status="read-only" @update:content="content = $event" @save="() => {}"><div v-if="error" class="page-error">{{ error }}</div></SourceEditor></template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import SourceEditor from '../components/SourceEditor.vue'
import { api } from '../api/client'
const route = useRoute()
const unit = computed(() => String(route.query.unit || 'Unit'))
const type = computed(() => String(route.query.type || ''))
const version = computed(() => String(route.query.version || ''))
const path = computed(() => `units/${type.value}/${version.value}/description.yaml`)
const content = ref('')
const error = ref('')
onMounted(async () => {
  try { const data = await api<{ content?: string }>(`/hub-api/extensions/units/${encodeURIComponent(type.value)}/${encodeURIComponent(version.value)}/source`); content.value = data.content || '' }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
})
</script>
