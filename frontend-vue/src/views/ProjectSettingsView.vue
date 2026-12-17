<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="content project-settings-page">
    <section class="project-heading"><div><h1>{{ settings?.name || projectName }}</h1><p>Project workspace</p></div><div class="project-heading-meta"><span class="soft-pill">{{ settings?.integrationType || 'integration' }}</span></div></section>
    <div v-if="error" class="editor-error">{{ error }}</div>
    <div v-if="saved" class="editor-success">Settings saved.</div>
    <section v-if="settings" class="panel project-settings-panel"><div class="project-section-head"><div><div class="eyebrow">GENERAL</div><h2>Project</h2></div></div><div class="settings-grid"><label class="settings-field"><span>Project name</span><input v-model="form.name" autocomplete="off"></label></div></section>
    <section v-if="settings?.integrationType !== 'gitlab'" class="panel project-settings-panel"><div class="project-section-head"><div><div class="eyebrow">LOCAL</div><h2>Local Git project</h2></div></div><p class="settings-copy">This is a local Git project. Radar owns its repository and every branch worktree under the projects volume; main branches are read-only and change only by merging the working branch into them.</p><div class="settings-readonly"><span>Workspace</span><code>{{ settings?.name || '—' }}</code></div></section>
    <section v-if="settings?.integrationType === 'gitlab'" class="panel project-settings-panel"><div class="project-section-head"><div><div class="eyebrow">GIT</div><h2>GitLab integration</h2></div></div><p class="settings-copy">Radar keeps a Git worktree for every branch of this GitLab repository. Changes to non-main branches are committed and pushed to GitLab; main branches are read-only and merges happen in GitLab. When GitLab runs in Docker, use <code>host.docker.internal</code> instead of <code>localhost</code>.</p><div class="settings-grid"><label class="settings-field settings-wide"><span>Repository URL</span><input v-model="form.gitUrl" autocomplete="off" placeholder="http://host.docker.internal:8929/group/project.git"></label><label class="settings-field"><span>Access token</span><input v-model="form.token" type="password" :placeholder="settings?.hasToken ? 'saved — leave blank to keep' : 'GitLab access token'"></label><label class="settings-field"><span>Main branch</span><input v-model="form.branch" autocomplete="off" readonly></label><label class="settings-field"><span>Radar project path</span><input v-model="form.radarPath" autocomplete="off" placeholder="." readonly></label><label class="settings-field settings-wide"><span>Webhook URL</span><input :value="webhookUrl" readonly></label><label class="settings-field settings-wide"><span>Webhook secret</span><input v-model="form.webhookSecret" type="password" :placeholder="settings?.hasWebhookSecret ? 'saved — leave blank to keep' : 'leave blank to keep saved secret'"></label></div><div class="settings-checkout"><div><span class="eyebrow">CHECKOUT</span><strong>{{ settings?.checkoutState || 'Not checked out yet' }}</strong><small>{{ settings?.checkoutError || '' }}</small></div><button class="btn btn-ghost" type="button" @click="checkout">Checkout now</button></div></section>
    <div class="settings-actions"><RouterLink class="btn btn-ghost" :to="{ path: '/project', query: { projectId: projectName, branchId: String(route.query.branchId || '') } }">Back to project</RouterLink><button class="btn btn-primary" type="button" :disabled="busy" @click="save">{{ busy ? 'Saving…' : 'Save settings' }}</button></div>
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>project settings</span><span class="footer-spacer"></span><span class="mono">settings</span></footer>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api, jsonRequest } from '../api/client'
import type { Project } from '../api/types'
interface Settings { name: string; folderPath?: string; integrationType?: string; gitUrl?: string; branch?: string; radarPath?: string; hasToken?: boolean; hasWebhookSecret?: boolean; webhookUrl?: string; checkoutState?: string; checkoutError?: string }
const route = useRoute()
const projectName = computed(() => String(route.query.projectId || ''))
const settings = ref<Settings | null>(null)
const error = ref('')
const saved = ref(false)
const busy = ref(false)
const form = reactive({ name: '', gitUrl: '', token: '', branch: 'main', radarPath: '.', webhookSecret: '' })
const webhookUrl = computed(() => settings.value?.webhookUrl ? `${window.location.origin}${settings.value.webhookUrl}` : '—')
async function load() {
  try {
    const projects = await api<Project[]>('/api/projects')
    const project = projects.find((item) => item.id === projectName.value)
    if (!project) throw new Error('Project not found')
    settings.value = await api<Settings>(`/api/projects/${project.id}/settings`)
    form.name = settings.value.name || ''
    form.gitUrl = settings.value.gitUrl || ''
    form.branch = settings.value.branch || 'main'
    form.radarPath = settings.value.radarPath || '.'
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function save() {
  try {
    const projects = await api<Project[]>('/api/projects')
    const project = projects.find((item) => item.id === projectName.value)
    if (!project) throw new Error('Project not found')
    const body: Record<string, string> = { name: form.name }
    if (settings.value?.integrationType === 'gitlab') Object.assign(body, { gitUrl: form.gitUrl, token: form.token, branch: form.branch, radarPath: form.radarPath, webhookSecret: form.webhookSecret })
    busy.value = true; error.value = ''; saved.value = false
    settings.value = await api<Settings>(`/api/projects/${project.id}/settings`, jsonRequest(body, 'PUT'))
    saved.value = true
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
async function checkout() {
  try {
    const projects = await api<Project[]>('/api/projects')
    const project = projects.find((item) => item.id === projectName.value)
    if (!project) return
    await api(`/api/projects/${project.id}/checkout`, { method: 'POST' })
    await load()
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
onMounted(load)
</script>
