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
  <div class="content">
    <section class="hero"><div class="hero-copy"><h1 class="title-with-icon"><span class="title-radar"><AppIcon name="radar" :size="22" /></span>Ground</h1><p>Manage ecosystem grounds, inspect their state and start or stop them.</p></div></section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <section class="panel"><div class="project-section-head"><div><div class="eyebrow">ECOSYSTEMS</div><h2>Grounds</h2></div><span class="soft-pill">{{ ecosystems.length }}</span></div><div v-if="!ecosystems.length" class="vue-empty">No ecosystems available.</div><div v-for="ecosystem in ecosystems" :key="ecosystem.projectId + ecosystem.name" class="project-item"><code class="project-feature-name">{{ ecosystem.name }}</code><span class="project-badge">{{ ecosystem.projectId }}</span><span class="project-item-end"><span class="soft-pill">{{ statuses[ecosystem.name] || 'unknown' }}</span><button class="btn btn-ghost" type="button" @click="start(ecosystem)">Start</button><button class="btn btn-ghost" type="button" @click="stop(ecosystem)">Stop</button></span></div></section>
  </div>
</template>
<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { api } from '../api/client'
import type { EcosystemSummary } from '../api/types'
const ecosystems = ref<EcosystemSummary[]>([])
const statuses = reactive<Record<string, string>>({})
const error = ref('')
async function load() {
  try {
    ecosystems.value = await api<EcosystemSummary[]>('/launcher-api/api/ecosystems')
    await Promise.all(ecosystems.value.map(async (ecosystem) => { try { const status = await api<{ state?: string; status?: string }>(`/orchestrator-api/api/grounds/${encodeURIComponent(ecosystem.name)}/status`); statuses[ecosystem.name] = status.state || status.status || 'unknown' } catch { statuses[ecosystem.name] = 'not started' } }))
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function start(ecosystem: EcosystemSummary) { try { await api(`/orchestrator-api/api/grounds/${encodeURIComponent(ecosystem.name)}/start`, { method: 'POST' }); await load() } catch (e) { error.value = e instanceof Error ? e.message : String(e) } }
async function stop(ecosystem: EcosystemSummary) { try { await api(`/orchestrator-api/api/grounds/${encodeURIComponent(ecosystem.name)}/stop`, { method: 'POST' }); await load() } catch (e) { error.value = e instanceof Error ? e.message : String(e) } }
onMounted(load)
</script>
