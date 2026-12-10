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
    <section class="settings-panel"><h1>Settings</h1><p class="vue-muted">Account, default project and AI provider token.</p>
      <div class="vue-grid-two">
        <section class="panel" style="padding:16px 18px"><div class="eyebrow">ACCOUNT</div><h2>{{ session?.userName || 'Not logged in' }}</h2><p class="vue-meta">{{ session?.email || '—' }}</p><p class="vue-meta">{{ session?.organizationName || '—' }}</p><p class="vue-meta">Default: {{ session?.defaultProject || 'All projects' }}</p><button v-if="session?.authenticated" class="btn btn-ghost" type="button" @click="logout">Logout</button></section>
        <section class="panel" style="padding:16px 18px"><div class="eyebrow">GENERAL</div><h2>Control room</h2><p class="vue-meta">Radar account and project defaults are shared between the classic and Vue frontends.</p></section>
      </div>
      <section class="panel" style="margin-top:14px;padding:16px 18px"><div class="eyebrow">TOKENS</div><h2>OpenAI-compatible provider</h2><div class="vue-form" style="padding:12px 0 0"><label>Base URL<input v-model="tokenForm.baseUrl" placeholder="https://api.example/v1"></label><label>Token<input v-model="tokenForm.token" type="password"></label><label>Provider<select v-model="tokenForm.providerType"><option value="openai">OpenAI compatible</option></select></label><label>Model<input v-model="tokenForm.model" placeholder="gpt-4o-mini"></label><label>Temperature<input v-model.number="tokenForm.temperature" type="number" step="0.1"></label><div class="vue-actions"><button class="btn btn-primary" type="button" @click="saveToken">Save token</button><button class="btn btn-ghost" type="button" @click="deleteToken">Remove</button></div></div></section>
    </section>
    <div v-if="error" class="page-error">{{ error }}</div>
  </div>
</template>
<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { api, jsonRequest } from '../api/client'
import { auth, loadAuth, logout as signOut } from '../api/auth'
const session = ref<Record<string, string> | null>(null)
const error = ref('')
const tokenForm = reactive({ token: '', baseUrl: '', providerType: 'openai', model: '', temperature: 0 })
async function load() {
  await loadAuth()
  try { session.value = await api<Record<string, string>>('/api/auth/status') } catch { session.value = null }
  try { const token = await api<typeof tokenForm | null>('/api/openapi-token'); if (token) Object.assign(tokenForm, token) } catch { /* no token */ }
}
async function saveToken() { try { await api('/api/openapi-token', jsonRequest({ ...tokenForm }, 'PUT')) } catch (e) { error.value = e instanceof Error ? e.message : String(e) } }
async function deleteToken() { try { await api('/api/openapi-token', { method: 'DELETE' }); tokenForm.token = '' } catch (e) { error.value = e instanceof Error ? e.message : String(e) } }
async function logout() { await signOut(); await load() }
onMounted(() => { void load(); void auth })
</script>
