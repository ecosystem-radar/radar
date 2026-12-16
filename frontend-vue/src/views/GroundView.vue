<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="content">
    <div class="ground-tabs" role="tablist"><button class="ground-tab" :class="{ active: tab === 'monitoring' }" type="button" @click="tab = 'monitoring'">Monitoring</button><button v-if="detailVisible" class="ground-tab" :class="{ active: tab === 'detail' }" type="button" @click="tab = 'detail'">{{ selectedName }}</button></div>
    <div v-if="error" class="page-error">{{ error }}</div>

    <section v-show="tab === 'monitoring'">
      <div class="ground-running-head running-grounds"><h2>Running grounds</h2></div>
      <div class="ground-table-wrap"><table class="ground-table"><thead><tr><th>Ground</th><th>Components</th><th>State</th><th></th></tr></thead><tbody>
        <tr v-for="ecosystem in runningGrounds" :key="ecosystem.ecosystemId" @click="openGround(ecosystem.ecosystemId)">
          <td><div class="ground-table-name"><span class="ground-table-icon"><AppIcon name="radar" :size="13" /></span><span>{{ ecosystem.name }}</span></div></td>
          <td><div class="ground-chips"><span class="soft-pill">{{ (statusOf(ecosystem.ecosystemId).components || []).length }} components</span></div></td>
          <td><span class="status-pill" :class="pill(statusOf(ecosystem.ecosystemId).overall)">{{ statusOf(ecosystem.ecosystemId).overall || '—' }}</span></td>
          <td class="ground-table-arrow"><AppIcon name="arrow-right" :size="12" /></td>
        </tr>
        <tr v-if="!runningGrounds.length"><td colspan="4"><div class="empty-inline">No running grounds.</div></td></tr>
      </tbody></table></div>

      <div class="ground-running-head running-plans"><h2>Running plans</h2></div>
      <div class="ground-table-wrap"><table class="ground-table"><thead><tr><th>Plan</th><th>Current</th><th>Progress</th><th>State</th><th></th></tr></thead><tbody>
        <tr v-for="plan in plans" :key="plan.id" @click="togglePlan(plan.id)">
          <td><div class="ground-table-name"><span class="ground-table-icon"><AppIcon name="play" :size="12" /></span><span>{{ plan.name || plan.planId }}</span></div><code class="control-run-path">{{ plan.planId }}</code></td>
          <td>{{ plan.currentFeatureId || plan.currentEcosystemId || '—' }}</td>
          <td><div class="control-run-progress"><span>{{ progress(plan) }}%</span><div class="progress-track"><div class="progress-fill" :style="{ width: progress(plan) + '%' }"></div></div></div></td>
          <td><span class="status-pill" :class="pill(plan.status)">{{ plan.status || '—' }}</span></td>
          <td class="ground-table-arrow"><AppIcon name="arrow-right" :size="12" /></td>
        </tr>
        <tr v-if="!plans.length"><td colspan="5"><div class="empty-inline">No running plans.</div></td></tr>
      </tbody></table></div>
      <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>running grounds and plans</span><span class="footer-spacer"></span><span class="mono">ground</span></footer>
    </section>

    <section v-show="tab === 'detail'">
      <section class="hero"><div class="hero-copy"><h1 class="title-with-icon"><span class="title-radar"><AppIcon name="radar" :size="22" /></span>Ground</h1><p>Manage the {{ selectedName }} ground, inspect its components and start or stop it.</p></div><div class="hero-actions"><button class="btn btn-primary" type="button" :disabled="busy" @click="startGround"><AppIcon name="play" :size="12" /><span>{{ busy ? 'Working…' : 'Start ecosystem' }}</span></button><button class="btn btn-ghost" type="button" :disabled="busy" @click="stopGround">Stop</button></div></section>
      <section class="stat-grid ground-stats">
        <article class="stat-card"><div class="stat-top"><span class="stat-icon blue"><AppIcon name="radar" :size="18" /></span><span class="stat-tag">ECOSYSTEM</span></div><div class="stat-value ecosystem-name">{{ selectedName || '—' }}</div><div class="stat-foot"><span>{{ statusOf(selected).overall || 'waiting' }}</span></div></article>
        <article class="stat-card"><div class="stat-top"><span class="stat-icon green"><AppIcon name="cube" :size="18" /></span><span class="stat-tag">COMPONENTS</span></div><div class="stat-value">{{ components.length }}</div><div class="stat-foot"><span>{{ statusOf(selected).elapsed || '—' }}</span></div></article>
      </section>
      <section class="panel ground-panel"><div class="panel-head"><div><div class="eyebrow">COMPONENTS</div><h2>Component progress</h2></div><div class="panel-head-right"><span class="status-pill" :class="pill(statusOf(selected).overall)">{{ statusOf(selected).overall || '—' }}</span></div></div><div class="component-table-wrap"><table class="component-table"><thead><tr><th>Component</th><th>Kind</th><th>Arch</th><th>Health</th><th>Status</th></tr></thead><tbody><tr v-for="component in components" :key="component.name"><td>{{ component.name }}</td><td>{{ component.kind || '—' }}</td><td>{{ component.arch || '—' }}</td><td>{{ component.health || '—' }}</td><td><span class="status-pill" :class="pill(component.status)">{{ component.status || '—' }}</span></td></tr><tr v-if="!components.length"><td colspan="5"><div class="empty-inline">Waiting for launcher status…</div></td></tr></tbody></table></div><div class="ground-foot"><span class="mini-dot"></span><span>polling <code>/status</code> every 3 seconds</span></div></section>
      <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>ground detail</span><span class="footer-spacer"></span><span class="mono">ground</span></footer>
    </section>
  </div>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { api } from '../api/client'
import type { EcosystemSummary, Project } from '../api/types'
interface Component { name: string; kind?: string; arch?: string; health?: string; status?: string }
interface GroundStatus { overall?: string; elapsed?: string; startedAt?: string; components?: Component[]; message?: string }
interface PlanRun { id: string; name?: string; planId?: string; status?: string; currentFeatureId?: string; currentEcosystemId?: string; completedFeatures?: number; totalFeatures?: number }
const ecosystems = ref<EcosystemSummary[]>([])
const selected = ref('')
const selectedName = computed(() => ecosystems.value.find((item) => item.ecosystemId === selected.value)?.name || selected.value)
const statuses = reactive<Record<string, GroundStatus>>({})
const plans = ref<PlanRun[]>([])
const tab = ref<'monitoring' | 'detail'>('monitoring')
const detailVisible = ref(false)
const busy = ref(false)
const error = ref('')
let timer: number | undefined
const currentStatus = computed(() => statuses[selected.value] || {})
const components = computed(() => currentStatus.value.components || [])
const runningGrounds = computed(() => ecosystems.value.filter((ecosystem) => ['UP', 'STARTING', 'PENDING', 'STOPPING', 'RUNNING', 'FAILED'].includes(statuses[ecosystem.ecosystemId]?.overall || '')))
function statusOf(id: string): GroundStatus { return statuses[id] || {} }
function pill(value?: string) { return value === 'UP' || value === 'RUNNING' || value === 'PASSED' ? 'ok' : value === 'FAILED' ? 'error' : value === 'STARTING' || value === 'PENDING' ? 'warn' : 'neutral' }
function progress(plan: PlanRun) { const total = Number(plan.totalFeatures) || 0; return total ? Math.min(100, Math.round((Number(plan.completedFeatures) || 0) / total * 100)) : 0 }
async function refreshStatus(ecosystemId: string) { try { statuses[ecosystemId] = await api<GroundStatus>(`/orchestrator-api/api/grounds/status?ecosystemId=${encodeURIComponent(ecosystemId)}`) } catch { statuses[ecosystemId] = { overall: 'STOPPED' } } }
async function load() {
  try {
    const projects = await api<Project[]>('/api/projects')
    const project = projects.find((item) => item.builtIn) || projects[0]
    if (!project?.mainBranchId) { ecosystems.value = []; return }
    const all = await api<EcosystemSummary[]>(`/launcher-api/api/ecosystems?branchId=${encodeURIComponent(project.mainBranchId)}`)
    const unique = new Map<string, EcosystemSummary>(); all.forEach((item) => unique.set(item.ecosystemId, item)); ecosystems.value = [...unique.values()]
    await Promise.all(ecosystems.value.map((item) => refreshStatus(item.ecosystemId)))
    plans.value = await api<PlanRun[]>('/tests-api/api/feature/plan/runs').catch(() => [])
    if (!selected.value) selected.value = ecosystems.value[0]?.ecosystemId || ''
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
function openGround(ecosystemId: string) { selected.value = ecosystemId; detailVisible.value = true; tab.value = 'detail'; void refreshStatus(ecosystemId) }
function togglePlan(id: string) { void id }
async function startGround() {
  if (!selected.value) return
  busy.value = true; error.value = ''
  try { await api(`/orchestrator-api/api/grounds/start?ecosystemId=${encodeURIComponent(selected.value)}&async=true`, { method: 'POST' }); setTimeout(load, 1500) }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
async function stopGround() {
  if (!selected.value) return
  busy.value = true; error.value = ''
  try { await api(`/orchestrator-api/api/grounds/stop?ecosystemId=${encodeURIComponent(selected.value)}`, { method: 'POST' }); setTimeout(load, 1000) }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
onMounted(() => { load(); timer = window.setInterval(load, 5000) })
onBeforeUnmount(() => { if (timer) window.clearInterval(timer) })
</script>
