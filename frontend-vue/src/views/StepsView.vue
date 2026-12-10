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
    <section class="hero"><div class="hero-copy"><h1>Steps library</h1><p>Reusable radar feature language steps available to features.</p></div></section>
    <div class="step-toolbar"><input v-model="query" class="step-search" placeholder="Search steps…"><span class="soft-pill">{{ filtered.length }} steps</span></div>
    <div v-if="error" class="page-error">{{ error }}</div>
    <div v-if="!filtered.length" class="step-empty">No steps match.</div>
    <div class="step-grid"><RouterLink v-for="step in filtered" :key="step.name" class="step-card" :to="{ path: '/step-view', query: { group: step.group, step: step.name } }"><div class="step-card-head"><span class="type-icon database"><AppIcon name="steps" /></span><div class="step-head-copy"><h3>{{ step.name }} <small>{{ step.group }}</small></h3></div><span class="type-pill">{{ step.type || 'step' }}</span></div><p class="step-description">{{ step.description || 'No description' }}</p><div class="step-foot"><span class="step-code">{{ step.name }} / definition.yaml</span><span class="copy-btn">Open <AppIcon name="arrow-right" :size="10" /></span></div></RouterLink></div>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { api } from '../api/client'
interface Step { name: string; group: string; type?: string; description?: string }
const steps = ref<Step[]>([])
const query = ref('')
const error = ref('')
const filtered = computed(() => { const q = query.value.trim().toLowerCase(); return steps.value.filter((step) => !q || `${step.name} ${step.group} ${step.type} ${step.description}`.toLowerCase().includes(q)) })
onMounted(async () => {
  try { const data = await api<{ steps?: Step[] }>('/hub-api/extensions/steps/catalog.json'); steps.value = data.steps || [] }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
})
</script>
