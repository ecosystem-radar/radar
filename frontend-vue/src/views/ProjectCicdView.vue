<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="content project-cicd-page">
    <section class="project-heading">
      <div><h1>CI/CD</h1><p>{{ project?.name || 'Project' }} · one runner per project</p></div>
      <div class="project-heading-actions"><RouterLink class="btn btn-ghost project-heading-button" :to="{ path: '/project-pipelines', query: { projectId: projectName, branchId: String(route.query.branchId || '') } }"><AppIcon name="engine" :size="13" /><span>Pipelines</span></RouterLink></div>
    </section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <section class="panel project-section">
      <div class="project-section-head"><div><div class="eyebrow">PROJECT RUNNER</div><h2>Runner used by this project</h2></div><RouterLink class="runner-settings-link" :to="{ path: '/settings', query: { tab: 'runners' } }">Manage runners in Settings</RouterLink></div>
      <div v-if="currentRunner" class="runner-current">
        <span class="cicd-engine"><AppIcon name="engine" :size="20" /></span>
        <div class="runner-current-main">
          <div class="runner-title-line"><h2>{{ currentRunner.name }}</h2><span class="runner-status" :class="{ 'is-on': currentRunner.status === 'ATTACHED' }"><i></i>{{ runnerStatusLabel(currentRunner.status) }}</span><span v-if="currentRunner.defaultRunner" class="runner-default-badge">Default</span></div>
          <div class="runner-id-line"><span>id</span><code>{{ currentRunner.id }}</code><button class="cicd-copy" type="button" @click="copy(currentRunner.id)">{{ copied === currentRunner.id ? 'copied' : 'copy' }}</button></div>
          <div class="runner-meta">{{ runnerTypeLabel(currentRunner.type) }} <span>·</span> {{ runnerLastSeen(currentRunner.lastSeenAt) }}</div>
        </div>
        <span class="runner-current-badge">Current</span>
      </div>
      <div v-else class="vue-empty">No runner assigned to this project. Choose one from the registered runners below.</div>
    </section>
    <section class="panel project-section">
      <div class="project-section-head"><div><div class="eyebrow">AVAILABLE RUNNERS</div><h2>Choose a runner</h2></div><span class="runner-count">{{ runners.length }} registered</span></div>
      <div v-if="!runners.length" class="vue-empty">No runners registered yet. Add one below to get its start command.</div>
      <div v-else class="runner-choice-list">
        <article v-for="runner in runners" :key="runner.id" class="runner-choice" :class="{ 'is-current': runner.id === project?.runnerId }">
          <div class="runner-choice-main">
            <div class="runner-title-line"><strong>{{ runner.name }}</strong><span class="runner-status" :class="{ 'is-on': runner.status === 'ATTACHED' }"><i></i>{{ runnerStatusLabel(runner.status) }}</span><span v-if="runner.defaultRunner" class="runner-default-badge">Default</span></div>
            <div class="runner-choice-meta"><code>{{ runner.id }}</code><span>·</span><span>{{ runnerTypeLabel(runner.type) }}</span><span>·</span><span>{{ runnerLastSeen(runner.lastSeenAt) }}</span></div>
            <div class="runner-projects"><span class="runner-projects-label">Used by</span><span v-if="!runner.projects.length" class="runner-projects-empty">no projects yet</span><span v-for="project in runner.projects" :key="project.id" class="runner-project-pill">{{ project.name }}</span></div>
          </div>
          <button class="btn" :class="runner.id === project?.runnerId ? 'btn-ghost' : 'btn-primary'" type="button" :disabled="runner.id === project?.runnerId" @click="assign(runner)">{{ runner.id === project?.runnerId ? 'Current runner' : 'Use for project' }}</button>
        </article>
      </div>
    </section>
    <section class="panel project-section">
      <div class="project-section-head"><div><div class="eyebrow">ADD RUNNER</div><h2>Connect another runner</h2></div><button class="btn btn-primary" type="button" @click="addDialog?.show()"><AppIcon name="plus" :size="12" /><span>Add runner</span></button></div>
      <div class="runner-add-copy">Radar generates a unique runner id and a start command. Once the runner is attached, choose it from the list above.</div>
      <div v-if="createdRunner" class="cicd-console runner-command"><div class="cicd-console-bar"><span>START NEW RUNNER</span><button class="cicd-copy" type="button" @click="copy(runnerCommand(createdRunner))">{{ copied === runnerCommand(createdRunner) ? 'copied' : 'copy' }}</button></div><pre><span class="cicd-console-prompt">&gt; </span>{{ runnerCommand(createdRunner) }}</pre></div>
    </section>
    <AddRunnerDialog ref="addDialog" @created="onRunnerCreated" />
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import AddRunnerDialog from '../components/AddRunnerDialog.vue'
import { api, jsonRequest } from '../api/client'
import { runnerCommand, runnerLastSeen, runnerStatusLabel, runnerTypeLabel } from '../api/runners'
import type { Project, Runner } from '../api/types'
const route = useRoute()
const projectName = computed(() => String(route.query.projectId || ''))
const project = ref<Project | null>(null)
const runners = ref<Runner[]>([])
const error = ref('')
const copied = ref('')
const createdRunner = ref<Runner | null>(null)
const addDialog = ref<InstanceType<typeof AddRunnerDialog> | null>(null)
const currentRunner = computed(() => runners.value.find((runner) => runner.id === project.value?.runnerId) || null)
async function load() {
  try {
    project.value = await api<Project>(`/api/projects/${projectName.value}`)
    runners.value = await api<Runner[]>('/api/runners')
    error.value = ''
  } catch (cause) { error.value = cause instanceof Error ? cause.message : String(cause) }
}
async function assign(runner: Runner) {
  if (!project.value) return
  try {
    project.value = await api<Project>(`/api/projects/${project.value.id}/runner`, jsonRequest({ runnerId: runner.id }, 'PUT'))
    await load()
  } catch (cause) { error.value = cause instanceof Error ? cause.message : String(cause) }
}
async function onRunnerCreated(runner: Runner) { createdRunner.value = runner; await load() }
async function copy(text: string) {
  try { await navigator.clipboard.writeText(text); copied.value = text; window.setTimeout(() => { copied.value = '' }, 1600) } catch { /* clipboard unavailable */ }
}
onMounted(load)
</script>
