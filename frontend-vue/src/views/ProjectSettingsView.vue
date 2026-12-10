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
  <div class="content project-settings-page">
    <section class="project-heading"><div><h1>{{ projectName }}</h1><p>{{ settings?.folderPath || 'Project settings' }}</p></div><span class="soft-pill">{{ settings?.integrationType || 'project' }}</span></section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <section v-if="settings" class="panel project-settings-panel">
      <div class="settings-grid">
        <label class="settings-field"><span>Project name</span><input v-model="form.name"></label>
        <label v-if="settings.integrationType === 'git'" class="settings-field"><span>Repository URL</span><input v-model="form.gitUrl"></label>
        <label v-if="settings.integrationType === 'git'" class="settings-field"><span>Access token</span><input v-model="form.token" type="password" :placeholder="settings.hasToken ? 'saved — leave blank to keep' : 'GitLab access token'"></label>
        <label v-if="settings.integrationType === 'git'" class="settings-field"><span>Branch</span><input v-model="form.branch"></label>
        <label v-if="settings.integrationType === 'git'" class="settings-field"><span>Radar path</span><input v-model="form.radarPath"></label>
        <label v-if="settings.integrationType === 'git'" class="settings-field settings-wide"><span>Webhook secret</span><input v-model="form.webhookSecret" :placeholder="settings.hasWebhookSecret ? 'saved — leave blank to keep' : 'optional webhook secret'"></label>
      </div>
      <div class="settings-foot"><span class="vue-meta">{{ settings.checkoutState || 'not checked out' }} {{ settings.checkoutError || '' }}</span><div class="vue-actions"><button class="btn btn-ghost" type="button" @click="checkout">Checkout</button><button class="btn btn-primary" type="button" :disabled="busy" @click="save">{{ busy ? 'Saving…' : 'Save' }}</button></div></div>
    </section>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api, jsonRequest } from '../api/client'
import type { Project } from '../api/types'
interface Settings { name: string; folderPath?: string; integrationType?: string; gitUrl?: string; branch?: string; radarPath?: string; hasToken?: boolean; hasWebhookSecret?: boolean; checkoutState?: string; checkoutError?: string }
const route = useRoute()
const projectName = computed(() => String(route.query.project || ''))
const project = ref<Project | null>(null)
const settings = ref<Settings | null>(null)
const error = ref('')
const busy = ref(false)
const form = reactive({ name: '', gitUrl: '', token: '', branch: 'main', radarPath: '.', webhookSecret: '' })
async function load() {
  try {
    const projects = await api<Project[]>('/api/projects')
    project.value = projects.find((item) => item.name === projectName.value) || null
    if (!project.value) throw new Error('Project not found')
    settings.value = await api<Settings>(`/api/projects/${project.value.id}/settings`)
    form.name = settings.value.name || ''
    form.gitUrl = settings.value.gitUrl || ''
    form.branch = settings.value.branch || 'main'
    form.radarPath = settings.value.radarPath || '.'
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function save() {
  if (!project.value) return
  busy.value = true; error.value = ''
  try {
    const body: Record<string, string> = { name: form.name }
    if (settings.value?.integrationType === 'git') Object.assign(body, { gitUrl: form.gitUrl, token: form.token, branch: form.branch, radarPath: form.radarPath, webhookSecret: form.webhookSecret })
    settings.value = await api<Settings>(`/api/projects/${project.value.id}/settings`, jsonRequest(body, 'PUT'))
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
async function checkout() { if (!project.value) return; try { await api(`/api/projects/${project.value.id}/checkout`, { method: 'POST' }); await load() } catch (e) { error.value = e instanceof Error ? e.message : String(e) } }
onMounted(load)
</script>
