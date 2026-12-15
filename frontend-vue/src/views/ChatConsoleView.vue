<template>
  <div class="content">
    <section class="hero"><div class="hero-copy"><h1>AI console</h1><p>Describe an ecosystem or a change and the Creator, Verifier and Engineer will design it, write it and start its ground. Your conversation is saved when you return.</p></div></section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <div class="chat-layout">
      <section class="panel chat-panel">
        <div class="panel-head"><div><div class="eyebrow">CONVERSATION</div><h2>Radar assistant</h2></div><div class="panel-head-right"><span class="status-pill" :class="busy ? 'warn' : 'ok'">{{ busy ? 'THINKING' : 'ONLINE' }}</span></div></div>
        <div class="chat-log">
          <div v-if="!messages.length" class="chat-welcome"><div class="welcome-icon"><AppIcon name="chat" :size="24" /></div><h2>What should we build?</h2><p>Describe the ecosystem, or ask for a change to the current one.</p><div class="suggestions"><button v-for="suggestion in suggestions" :key="suggestion" class="suggestion" type="button" @click="text = suggestion">{{ suggestion }}</button></div></div>
          <div v-for="(message, index) in messages" :key="index" class="chat-msg" :class="message.role === 'user' ? 'user' : 'assistant'"><span class="msg-avatar"><AppIcon :name="message.role === 'user' ? 'chat' : 'radar'" :size="15" /></span><div class="msg-body"><div class="msg-meta"><span>{{ message.role === 'user' ? 'YOU' : (message.agent || 'RADAR') }}</span></div><div class="msg-bubble">{{ message.text }}</div></div></div>
        </div>
        <footer class="chat-composer"><form class="composer-form" @submit.prevent="send"><textarea v-model="text" rows="1" placeholder="Message the radar assistant…" :disabled="busy"></textarea><button class="send-btn" type="submit" :disabled="busy" aria-label="Send message"><AppIcon name="arrow" :size="15" /></button></form><div class="composer-hint">Enter to send · Shift + Enter for a new line</div></footer>
      </section>
      <aside class="chat-aside">
        <section class="panel side-panel"><div class="panel-head"><div><div class="eyebrow">CONSOLE</div><h2>Session</h2></div></div><div class="side-body"><label class="side-label">Project<select v-model="projectId" class="side-select"><option v-for="project in projects" :key="project.id" :value="project.projectId || project.id">{{ project.name }}</option></select></label><div class="side-separator"></div><button class="btn btn-ghost full" type="button" @click="newChat"><AppIcon name="plus" :size="12" /><span>New chat</span></button></div></section>
        <section class="panel side-panel"><div class="panel-head"><div><div class="eyebrow">PROVIDER</div><h2>AI token</h2></div></div><div class="side-body"><p class="vue-muted">Configure your provider URL, model and token.</p><button class="btn btn-ghost full" type="button" @click="tokenDialog?.showModal()">Configure AI provider</button></div></section>
      </aside>
    </div>
  </div>

  <dialog ref="tokenDialog" class="create-dialog" @submit.prevent="saveToken">
    <div class="create-dialog-body">
      <div class="create-dialog-head"><div><div class="eyebrow">AI TOKEN</div><h2>Configure your AI provider</h2></div></div>
      <p class="auth-copy">The AI console uses your own provider URL, model and token for chat and ecosystem generation. You can change them later in Settings → Tokens.</p>
      <div class="auth-field"><label>Provider URL</label><input v-model="provider.baseUrl" type="text" autocomplete="off" placeholder="https://api.deepseek.com/v1"></div>
      <div class="auth-field"><label>Model</label><input v-model="provider.model" type="text" autocomplete="off" placeholder="deepseek-chat"></div>
      <div class="auth-field"><label>Temperature</label><input v-model.number="provider.temperature" type="number" min="0" max="2" step="0.1"></div>
      <div class="auth-field"><label>Token</label><input v-model="provider.token" type="password" autocomplete="off" placeholder="sk-…"></div>
      <div v-if="tokenError" class="create-error">{{ tokenError }}</div>
      <div class="create-actions"><button class="btn btn-ghost" type="button" @click="tokenDialog?.close()">Cancel</button><button class="btn btn-primary" type="submit">Save token</button></div>
    </div>
  </dialog>
</template>
<script setup lang="ts">
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { api, jsonRequest } from '../api/client'
import type { Project } from '../api/types'
interface Message { role: 'user' | 'assistant'; text: string; agent?: string }
const projects = ref<Project[]>([])
const projectId = ref('')
const messages = ref<Message[]>([])
const text = ref('')
const busy = ref(false)
const error = ref('')
const tokenDialog = ref<HTMLDialogElement | null>(null)
const tokenError = ref('')
const provider = reactive({ token: '', baseUrl: '', model: '', type: 'openai', temperature: 0 })
let source: EventSource | null = null
let sessionId = ''
const suggestions = ['Create an ecosystem with Postgres and a REST API', 'Add a Kafka unit to this ecosystem', 'Add an HTTP endpoint check']
async function load() {
  try {
    projects.value = await api<Project[]>('/api/projects')
    if (!projectId.value) projectId.value = projects.value[0]?.projectId || projects.value[0]?.id || ''
    const token = await api<typeof provider | null>('/api/openapi-token').catch(() => null)
    if (token) Object.assign(provider, token)
    if (!provider.token || !provider.baseUrl || !provider.model) setTimeout(() => tokenDialog.value?.showModal(), 0)
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
async function saveToken() {
  tokenError.value = ''
  if (!provider.baseUrl || !provider.model || !provider.token) { tokenError.value = 'Provider URL, model and token are required.'; return }
  try { await api('/api/openapi-token', jsonRequest({ ...provider }, 'PUT')); tokenDialog.value?.close() }
  catch (e) { tokenError.value = e instanceof Error ? e.message : String(e) }
}
function add(role: 'user' | 'assistant', message: string, agent = '') { messages.value.push({ role, text: message, agent }) }
async function send() {
  const message = text.value.trim()
  if (!message || busy.value) return
  if (!provider.token || !provider.baseUrl || !provider.model) { tokenDialog.value?.showModal(); return }
  text.value = ''; busy.value = true; error.value = ''
  add('user', message)
  try {
    const response = await fetch('/agent-api/sessions', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ request: message, projectId: projectId.value, threadId: sessionId, provider: { type: provider.type, base_url: provider.baseUrl, api_key: provider.token, model: provider.model, temperature: provider.temperature } }) })
    const body = await response.json()
    if (!response.ok) throw new Error(body.error || body.message || `HTTP ${response.status}`)
    if (!sessionId) sessionId = body.sessionId
    source = new EventSource(`/agent-api/sessions/${encodeURIComponent(body.sessionId)}/events`)
    source.onmessage = (event) => {
      try {
        const data = JSON.parse(event.data)
        if (data.type === 'comment') add('assistant', data.message, data.agent)
        if (data.type === 'error') { add('assistant', data.message || 'Agent error', data.agent || 'Engineer'); finish() }
        if (data.type === 'done') finish()
      } catch { /* ignore malformed events */ }
    }
    source.onerror = () => { add('assistant', 'The live session connection was interrupted.'); finish() }
  } catch (e) { add('assistant', `Could not start the live session: ${e instanceof Error ? e.message : e}`); busy.value = false }
}
function finish() { source?.close(); source = null; busy.value = false }
function newChat() { finish(); sessionId = ''; messages.value = []; error.value = '' }
onBeforeUnmount(finish)
onMounted(load)
</script>
