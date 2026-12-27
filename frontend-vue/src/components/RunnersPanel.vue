<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="runner-settings">
    <div class="runner-settings-head">
      <div>
        <div class="eyebrow accent">GENERAL SETTINGS</div>
        <h1>Runners</h1>
        <p class="settings-copy">Registered runners available to projects in this workspace.</p>
      </div>
      <button class="btn btn-primary" type="button" @click="addDialog?.show()"><AppIcon name="plus" :size="12" /><span>Add runner</span></button>
    </div>
    <div v-if="error" class="page-error">{{ error }}</div>
    <div v-if="!runners.length" class="vue-empty">No runners yet. Add a runner to generate its start command.</div>
    <div v-else class="runner-list">
      <article v-for="runner in runners" :key="runner.id" class="runner-card" :class="{ 'is-default': runner.defaultRunner }">
        <div class="runner-card-head">
          <span class="cicd-engine"><AppIcon name="engine" :size="20" /></span>
          <div class="runner-card-title">
            <div class="runner-title-line">
              <h2>{{ runner.name }}</h2>
              <span class="runner-status" :class="{ 'is-on': runner.status === 'ATTACHED' }"><i></i>{{ runnerStatusLabel(runner.status) }}</span>
              <span v-if="runner.defaultRunner" class="runner-default-badge">Default</span>
            </div>
            <div class="runner-id-line"><span>id</span><code>{{ runner.id }}</code><button class="cicd-copy" type="button" @click="copy(runner.id)">{{ copied === runner.id ? 'copied' : 'copy' }}</button></div>
            <div class="runner-meta">{{ runnerTypeLabel(runner.type) }} <span>·</span> {{ runnerLastSeen(runner.lastSeenAt) }}</div>
          </div>
          <label class="runner-default-toggle"><input type="checkbox" :checked="runner.defaultRunner" :disabled="savingDefault === runner.id" @change="toggleDefault(runner, $event)"><span>Default for new projects</span></label>
          <button class="cicd-remove" type="button" title="Delete runner" @click="remove(runner)"><AppIcon name="trash" :size="12" /></button>
        </div>
        <div class="runner-projects"><span class="runner-projects-label">Used by</span><span v-if="!runner.projects.length" class="runner-projects-empty">no projects yet</span><span v-for="project in runner.projects" :key="project.id" class="runner-project-pill">{{ project.name }}</span></div>
        <div class="cicd-console runner-command"><div class="cicd-console-bar"><span>START RUNNER</span><button class="cicd-copy" type="button" @click="copy(runnerCommand(runner))">{{ copied === runnerCommand(runner) ? 'copied' : 'copy' }}</button></div><pre><span class="cicd-console-prompt">&gt; </span>{{ runnerCommand(runner) }}</pre></div>
      </article>
    </div>
    <AddRunnerDialog ref="addDialog" @created="onCreated" />
  </div>
</template>
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api, jsonRequest } from '../api/client'
import { runnerCommand, runnerLastSeen, runnerStatusLabel, runnerTypeLabel } from '../api/runners'
import type { Runner } from '../api/types'
import AddRunnerDialog from './AddRunnerDialog.vue'
import AppIcon from './AppIcon.vue'
const runners = ref<Runner[]>([])
const error = ref('')
const savingDefault = ref('')
const copied = ref('')
const addDialog = ref<InstanceType<typeof AddRunnerDialog> | null>(null)
async function load() {
  try { runners.value = await api<Runner[]>('/api/runners'); error.value = '' }
  catch (cause) { error.value = cause instanceof Error ? cause.message : String(cause) }
}
async function onCreated() { await load() }
async function toggleDefault(runner: Runner, event: Event) {
  const input = event.target as HTMLInputElement
  savingDefault.value = runner.id
  try {
    await api(`/api/runners/${runner.id}/default`, jsonRequest({ defaultRunner: input.checked }, 'PATCH'))
    await load()
  } catch (cause) {
    input.checked = !input.checked
    error.value = cause instanceof Error ? cause.message : String(cause)
  } finally { savingDefault.value = '' }
}
async function remove(runner: Runner) {
  if (!window.confirm(`Delete runner ${runner.name}? Projects using it will lose their runner assignment.`)) return
  try { await api(`/api/runners/${runner.id}`, { method: 'DELETE' }); await load() }
  catch (cause) { error.value = cause instanceof Error ? cause.message : String(cause) }
}
async function copy(text: string) {
  try { await navigator.clipboard.writeText(text); copied.value = text; window.setTimeout(() => { copied.value = '' }, 1600) } catch { /* clipboard unavailable */ }
}
onMounted(load)
</script>
