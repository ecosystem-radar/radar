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
    <section class="hero scan-hero"><div class="hero-copy"><h1>Units library</h1><p>Available ecosystem unit types. Open a unit to inspect its <code>description.yaml</code>.</p></div></section>
    <section class="panel scan-toolbar"><div class="scan-toolbar-row"><label class="scan-search"><AppIcon name="search" :size="13" /><input v-model="query" type="search" placeholder="Search units or tags…" autocomplete="off"></label><span class="soft-pill">{{ filtered.length }} units</span></div></section>
    <div class="unit-tags"><span class="unit-tags-label">TAGS</span><div class="filter-tabs"><button v-for="tag in tags" :key="tag.name" class="filter-tab" :class="{ active: selectedTag === tag.name }" type="button" @click="selectedTag = tag.name">{{ tag.name }} <b>{{ tag.count }}</b></button></div></div>
    <div v-if="error" class="page-error">{{ error }}</div>
    <div class="step-groups">
      <section class="step-group"><div class="group-head"><span class="group-icon other"><AppIcon name="cube" :size="15" /></span><div class="group-copy"><h2>Available units</h2><p>Ecosystem facility types available to project ecosystems.</p></div><span class="group-count">{{ filtered.length }}</span></div>
        <div v-if="!filtered.length" class="step-empty">No ecosystem units match.</div>
        <div class="step-grid"><RouterLink v-for="unit in filtered" :key="unit.name" class="step-card" :to="{ path: '/eco-unit-view', query: { unit: unit.name, type: unit.type, version: unit.version } }"><div class="step-card-head"><span class="type-icon database"><AppIcon name="cube" :size="13" /></span><div class="step-head-copy"><h3>{{ unit.type }} <small>v{{ unit.version }}</small></h3></div><span class="type-pill">unit</span></div><p class="step-description">{{ unit.description || 'No description' }}</p><div class="step-foot"><span class="step-code">{{ unit.name }} / description.yaml</span><span class="copy-btn">Open <AppIcon name="arrow-right" :size="10" /></span></div></RouterLink></div>
      </section>
    </div>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { api } from '../api/client'
interface Unit { name: string; type: string; version: string; description?: string }
const units = ref<Unit[]>([])
const query = ref('')
const selectedTag = ref('all')
const error = ref('')
const tags = computed(() => { const counts = new Map<string, number>(); units.value.forEach((unit) => counts.set(unit.type, (counts.get(unit.type) || 0) + 1)); return [{ name: 'all', count: units.value.length }, ...[...counts.entries()].map(([name, count]) => ({ name, count }))] })
const filtered = computed(() => { const q = query.value.trim().toLowerCase(); return units.value.filter((unit) => (selectedTag.value === 'all' || unit.type === selectedTag.value) && (!q || `${unit.name} ${unit.type} ${unit.version} ${unit.description || ''}`.toLowerCase().includes(q))) })
onMounted(async () => {
  try {
    const data = await api<{ units?: Array<{ name: string; type: string; version: string; groundType?: string }> }>('/hub-api/extensions/units/catalog.json')
    units.value = (data.units || []).map((unit) => ({ name: unit.name, type: unit.type, version: unit.version, description: `${unit.groundType || 'docker'} unit extension` }))
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
})
</script>
<style scoped>
.unit-tags { display: flex; align-items: center; gap: 10px; margin: -4px 0 14px; padding: 0 2px; flex-wrap: wrap; }
.unit-tags-label { color: var(--muted-2); font-family: var(--mono); font-size: 8px; letter-spacing: .12em; }
.unit-tags .filter-tabs { flex-wrap: wrap; }
</style>
