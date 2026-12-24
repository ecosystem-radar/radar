<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="content">
    <section class="project-heading"><div><h1>Runners</h1><p>{{ project?.name || 'Project' }} · external runners for this project</p></div><div class="project-heading-actions"><RouterLink class="btn btn-ghost project-heading-button" :to="{ path: '/project-pipelines', query: { projectId: projectName, branchId: String(route.query.branchId || '') } }"><AppIcon name="engine" :size="13" /><span>Pipelines</span></RouterLink></div></section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <section class="panel project-section">
      <div class="project-section-head"><div><div class="eyebrow">RUNNERS</div><h2>Available runners</h2></div><button class="btn btn-primary" type="button" @click="addDialog?.showModal()"><AppIcon name="plus" :size="12" /><span>Add runner</span></button></div>
      <div v-if="!runners.length" class="vue-empty">No runners yet. Use Add runner to attach one.</div>
      <div v-else class="cicd-runners">
        <article v-for="runner in runners" :key="runner.id" class="cicd-runner">
          <div class="cicd-runner-main">
            <div class="cicd-runner-name"><span class="cicd-engine"><AppIcon name="engine" :size="22" /></span><div class="cicd-runner-title"><strong>{{ runner.name }}</strong><div class="cicd-runner-id"><span>id</span><code>{{ runner.id }}</code><button class="cicd-copy" type="button" @click="copy(runner.id)">copy</button></div><div class="cicd-runner-badges"><span class="cicd-type" :class="`cicd-type-${runner.type}`">{{ typeLabel(runner.type) }}</span><span class="cicd-status" :class="{ 'is-on': runner.status === 'ATTACHED' }">{{ statusLabel(runner.status) }}</span></div></div></div>
            <div class="cicd-console"><div class="cicd-console-bar"><span>TERMINAL</span><button class="cicd-copy" type="button" @click="copy(command(runner))">copy</button></div><pre><span class="cicd-console-prompt">&gt; </span>{{ command(runner) }}</pre></div>
            <div class="cicd-runner-meta">{{ runner.lastSeenAt ? `last seen ${new Date(runner.lastSeenAt).toLocaleString()}` : 'not seen yet' }}</div>
          </div>
          <button class="cicd-remove" type="button" title="Remove runner" @click="remove(runner)"><AppIcon name="x" :size="11" /></button>
        </article>
      </div>
    </section>
  </div>
  <dialog ref="addDialog" class="create-dialog add-project-dialog"><div class="create-dialog-body"><div class="create-dialog-head"><div><div class="eyebrow">RUNNER</div><h2>Add runner</h2></div><button class="icon-button" type="button" @click="addDialog?.close()"><AppIcon name="x" /></button></div><div class="vue-form" style="padding:0"><label>Runner name<input v-model="runnerName"></label><label>Type<select v-model="runnerType"><option value="docker-mac">Docker · macOS</option><option value="docker-windows">Docker · Windows</option><option value="kubernetes">Kubernetes</option></select></label></div><div v-if="addError" class="page-error">{{ addError }}</div><div class="vue-dialog-actions"><button class="btn btn-ghost" type="button" @click="addDialog?.close()">Cancel</button><button class="btn btn-primary" type="button" :disabled="busy" @click="addRunner">Add runner</button></div></div></dialog>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { api, jsonRequest } from '../api/client'
import type { Project } from '../api/types'
interface Runner { id: string; name: string; type: string; status: string; lastSeenAt?: string }
const route = useRoute()
const projectName = computed(() => String(route.query.projectId || ''))
const project = ref<Project | null>(null)
const runners = ref<Runner[]>([])
const error = ref('')
const addError = ref('')
const busy = ref(false)
const runnerName = ref('')
const runnerType = ref('docker-mac')
const addDialog = ref<HTMLDialogElement | null>(null)
function typeLabel(type: string) { return ({ 'docker-mac': 'Docker · macOS', 'docker-windows': 'Docker · Windows', kubernetes: 'Kubernetes' } as Record<string, string>)[type] || type }
function statusLabel(status: string) { return status === 'PENDING' ? 'WAITING FOR RUNNER' : status }
function command(runner: Runner) { return `start-runner.sh --runner-id="${runner.id}" --central-url="http://localhost:8090" --runner-name="${runner.name}" --runner-type="${runner.type}"` }
async function copy(text: string) { try { await navigator.clipboard.writeText(text) } catch { /* ignore */ } }
async function load() {
  try { const projects = await api<Project[]>('/api/projects'); project.value = projects.find((item) => item.id === projectName.value) || null; if (!project.value) throw new Error('Project not found'); runners.value = await api<Runner[]>(`/api/projects/${project.value.id}/runners`) }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function addRunner() {
  if (!project.value || !runnerName.value.trim()) { addError.value = 'Runner name is required.'; return }
  busy.value = true; addError.value = ''
  try { await api(`/api/projects/${project.value.id}/runners`, jsonRequest({ name: runnerName.value.trim(), type: runnerType.value })); runnerName.value = ''; addDialog.value?.close(); await load() }
  catch (e) { addError.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
async function remove(runner: Runner) { if (!project.value || !window.confirm('Remove this runner from the project?')) return; try { await api(`/api/projects/${project.value.id}/runners/${runner.id}`, { method: 'DELETE' }); await load() } catch (e) { error.value = e instanceof Error ? e.message : String(e) } }
onMounted(load)
</script>
