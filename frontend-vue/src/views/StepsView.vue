<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="content">
    <section class="hero scan-hero"><div class="hero-copy"><h1>Steps library</h1></div></section>
    <section class="panel scan-toolbar"><div class="scan-toolbar-row"><label class="scan-search"><AppIcon name="search" :size="13" /><input v-model="query" type="search" placeholder="Search steps, templates, parameters…" autocomplete="off"></label><span class="soft-pill">{{ visible.length }} steps</span></div></section>
    <div class="step-tags"><span class="step-tags-label">TAGS</span><div class="filter-tabs"><button v-for="tag in tags" :key="tag.name" class="filter-tab" :class="{ active: selectedTag === tag.name }" type="button" @click="selectedTag = tag.name">{{ tag.label }} <b>{{ tag.count }}</b></button></div></div>
    <div v-if="error" class="page-error">{{ error }}</div>
    <div class="step-groups">
      <div v-if="!visible.length" class="step-empty">No steps match the current filter.</div>
      <section v-for="group in visibleGroups" :key="group.name" class="step-group"><div class="group-head"><div class="group-copy"><h2>{{ group.label }}</h2></div><span class="group-count">{{ group.steps.length }} step{{ group.steps.length === 1 ? '' : 's' }}</span></div><div class="step-grid"><RouterLink v-for="step in group.steps" :key="step.name + step.group" class="step-card" :to="{ path: '/step-view', query: { step: step.name, group: step.group } }"><div class="step-card-head"><span class="step-caret" aria-hidden="true"></span><div class="step-head-copy"><h3 :title="step.name">{{ step.name }}</h3></div><span class="type-pill" :class="step.type || 'step'">{{ step.type || 'step' }}</span></div></RouterLink></div></section>
    </div>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { api } from '../api/client'
interface Step { name: string; group: string; type?: string; description?: string; stepDefinition?: string[]; parameters?: Array<{ name: string; description?: string }> }
const labels: Record<string, string> = { graphql: 'GraphQL', database: 'Database', kafka: 'Kafka', json: 'JSON', xml: 'XML', chromium: 'Chromium' }
const steps = ref<Step[]>([])
const query = ref('')
const selectedTag = ref('all')
const error = ref('')
const groupOrder = ['graphql', 'database', 'kafka', 'json', 'xml', 'chromium']
const groups = computed(() => [...new Set(steps.value.map((step) => step.group).filter(Boolean))].sort((a, b) => { const order = (name: string) => groupOrder.indexOf(name) < 0 ? 99 : groupOrder.indexOf(name); return order(a) - order(b) || a.localeCompare(b) }))
const tags = computed(() => [{ name: 'all', label: 'All', count: steps.value.length }, ...groups.value.map((group) => ({ name: group, label: labels[group] || group, count: steps.value.filter((step) => step.group === group).length }))])
function matches(step: Step) {
  if (selectedTag.value !== 'all' && step.group !== selectedTag.value) return false
  const q = query.value.trim().toLowerCase()
  if (!q) return true
  return [step.name, step.type, step.group, step.description, ...(step.stepDefinition || []), ...(step.parameters || []).flatMap((param) => [param.name, param.description])].join(' ').toLowerCase().includes(q)
}
const visible = computed(() => steps.value.filter(matches))
const visibleGroups = computed(() => groups.value.map((name) => ({ name, label: labels[name] || name, steps: visible.value.filter((step) => step.group === name) })).filter((group) => group.steps.length))
onMounted(async () => {
  try { const data = await api<{ steps?: Step[] }>('/hub-api/extensions/steps/catalog.json'); steps.value = data.steps || [] }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
})
</script>
<style scoped>
.step-tags { display: flex; align-items: center; gap: 10px; margin: -4px 0 14px; padding: 0 2px; flex-wrap: wrap; }
.step-tags-label { color: var(--muted-2); font-family: var(--mono); font-size: 8px; letter-spacing: .12em; }
.step-tags .filter-tabs { flex-wrap: wrap; }
</style>
