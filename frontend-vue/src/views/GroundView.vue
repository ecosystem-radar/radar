<template>
  <div class="content">
    <section class="hero"><div class="hero-copy"><h1 class="title-with-icon"><span class="title-radar"><AppIcon name="radar" :size="22" /></span>Ground</h1><p>Manage ecosystem grounds, inspect components and start or stop the selected ground.</p></div><div class="hero-actions"><button class="btn btn-primary" type="button" :disabled="busy" @click="startGround"><AppIcon name="play" :size="12" /><span>{{ busy ? 'Working…' : 'Start ecosystem' }}</span></button><button class="btn btn-ghost" type="button" :disabled="busy" @click="stopGround"><span>Stop</span></button></div></section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <section class="stat-grid ground-stats">
      <article class="stat-card"><div class="stat-top"><span class="stat-icon blue"><AppIcon name="radar" :size="18" /></span><span class="stat-tag">ECOSYSTEM</span></div><div class="stat-value">{{ selected || '—' }}</div><div class="stat-foot"><span>{{ ecosystems.length }} ecosystems</span></div></article>
      <article class="stat-card"><div class="stat-top"><span class="stat-icon green"><AppIcon name="cube" :size="18" /></span><span class="stat-tag">COMPONENTS</span></div><div class="stat-value">{{ components.length }}</div><div class="stat-foot"><span>{{ currentStatus.overall || 'waiting for ground' }}</span></div></article>
      <article class="stat-card"><div class="stat-top"><span class="stat-icon amber"><AppIcon name="radar" :size="18" /></span><span class="stat-tag">STATE</span></div><div class="stat-value">{{ currentStatus.overall || 'STOPPED' }}</div><div class="stat-foot"><span>{{ currentStatus.elapsed || '—' }}</span></div></article>
    </section>
    <section class="panel ground-panel">
      <div class="panel-head"><div><div class="eyebrow">GROUNDS</div><h2>Ecosystem grounds</h2></div><div class="panel-head-right"><span class="status-pill" :class="currentStatus.overall === 'UP' ? 'ok' : currentStatus.overall === 'FAILED' ? 'error' : 'neutral'">{{ currentStatus.overall || 'unknown' }}</span></div></div>
      <div class="ground-meta"><div class="meta-item"><span>selected</span><strong>{{ selected || '—' }}</strong></div><div class="meta-item"><span>started</span><strong>{{ currentStatus.startedAt || '—' }}</strong></div><div class="meta-item"><span>elapsed</span><strong>{{ currentStatus.elapsed || '—' }}</strong></div></div>
      <div class="component-table-wrap"><table class="component-table"><thead><tr><th>Ground</th><th>Project</th><th>State</th><th>Components</th></tr></thead><tbody><tr v-for="ecosystem in ecosystems" :key="ecosystem.projectId + ecosystem.name" class="ground-row" :class="{ 'is-selected': ecosystem.name === selected }" @click="select(ecosystem.name)"><td><strong>{{ ecosystem.name }}</strong></td><td>{{ ecosystem.projectId }}</td><td><span class="status-pill" :class="pill(statusOf(ecosystem.name).overall)">{{ statusOf(ecosystem.name).overall || 'STOPPED' }}</span></td><td>{{ (statusOf(ecosystem.name).components || []).length }}</td></tr><tr v-if="!ecosystems.length"><td colspan="4"><div class="empty-inline">No ecosystems available.</div></td></tr></tbody></table></div>
    </section>
    <section class="panel ground-panel" style="margin-top:14px"><div class="panel-head"><div><div class="eyebrow">COMPONENTS</div><h2>{{ selected || 'Ground' }} · component progress</h2></div></div><div class="component-table-wrap"><table class="component-table"><thead><tr><th>Component</th><th>Kind</th><th>Arch</th><th>Health</th><th>Status</th></tr></thead><tbody><tr v-for="component in components" :key="component.name"><td>{{ component.name }}</td><td>{{ component.kind || '—' }}</td><td>{{ component.arch || '—' }}</td><td>{{ component.health || '—' }}</td><td><span class="status-pill" :class="pill(component.status)">{{ component.status || '—' }}</span></td></tr><tr v-if="!components.length"><td colspan="5"><div class="empty-inline">No components reported yet.</div></td></tr></tbody></table></div></section>
  </div>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { api } from '../api/client'
import type { EcosystemSummary } from '../api/types'
interface Component { name: string; kind?: string; arch?: string; health?: string; status?: string }
interface GroundStatus { overall?: string; elapsed?: string; startedAt?: string; components?: Component[]; message?: string }
const ecosystems = ref<EcosystemSummary[]>([])
const selected = ref('')
const statuses = reactive<Record<string, GroundStatus>>({})
const busy = ref(false)
const error = ref('')
let timer: number | undefined
const currentStatus = computed(() => statuses[selected.value] || {})
const components = computed(() => currentStatus.value.components || [])
function statusOf(name: string): GroundStatus { return statuses[name] || {} }
function pill(value?: string) { return value === 'UP' || value === 'RUNNING' ? 'ok' : value === 'FAILED' ? 'error' : value === 'STARTING' ? 'warn' : 'neutral' }
async function refreshStatus(name: string) { try { statuses[name] = await api<GroundStatus>(`/orchestrator-api/api/grounds/${encodeURIComponent(name)}/status`) } catch { statuses[name] = { overall: 'STOPPED' } } }
async function load() {
  try {
    const all = await api<EcosystemSummary[]>('/launcher-api/api/ecosystems')
    const unique = new Map<string, EcosystemSummary>()
    all.forEach((item) => unique.set(item.name, item))
    ecosystems.value = [...unique.values()]
    await Promise.all(ecosystems.value.map((item) => refreshStatus(item.name)))
    if (!selected.value || !ecosystems.value.some((item) => item.name === selected.value)) selected.value = ecosystems.value[0]?.name || ''
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
function select(name: string) { selected.value = name; void refreshStatus(name) }
async function startGround() {
  if (!selected.value) return
  busy.value = true; error.value = ''
  try { await api(`/launcher-api/api/ecosystems/${encodeURIComponent(selected.value)}/createGround`, { method: 'POST' }).catch(() => {}); await api(`/orchestrator-api/api/grounds/${encodeURIComponent(selected.value)}/start?async=true`, { method: 'POST' }); setTimeout(load, 1500) }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
async function stopGround() {
  if (!selected.value) return
  busy.value = true; error.value = ''
  try { await api(`/orchestrator-api/api/grounds/${encodeURIComponent(selected.value)}/stop`, { method: 'POST' }); setTimeout(load, 1000) }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
onMounted(() => { load(); timer = window.setInterval(load, 5000) })
onBeforeUnmount(() => { if (timer) window.clearInterval(timer) })
</script>
