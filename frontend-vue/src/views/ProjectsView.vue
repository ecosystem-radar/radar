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
    <section class="hero project-hero">
      <div class="hero-copy"><h1>Projects</h1><p>Projects are linked to folders on your desktop. Each project exposes its ecosystems, plans and features to Radar.</p></div>
      <div class="hero-actions"><button class="btn btn-primary" type="button" @click="openAdd"><AppIcon name="plus" :size="12" /><span>Add project</span></button></div>
    </section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <section class="panel project-list-panel">
      <div class="project-list-head"><span class="eyebrow">CONNECTED PROJECTS</span><span class="soft-pill">{{ projects.length }} project{{ projects.length === 1 ? '' : 's' }}</span></div>
      <div v-if="loading" class="empty-inline">Loading projects…</div>
      <div v-else-if="!projects.length" class="empty-inline">No projects yet. Add your first project.</div>
      <div v-else class="project-list">
        <article v-for="project in projects" :key="project.id" class="project-row is-openable" tabindex="0" @click="openProject(project)" @keydown.enter="openProject(project)">
          <div class="project-main"><div class="project-icon"><AppIcon name="boxes" :size="18" /></div><div><strong><RouterLink class="project-link" :to="{ path: '/project', query: { project: project.projectId || project.name } }">{{ project.projectId || project.name }}</RouterLink></strong><small>{{ project.builtIn ? 'built-in' : project.integrationType === 'local_simlink' ? 'attached · draft mode' : project.integrationType || 'not configured' }}</small></div></div>
          <div class="project-stats"><span><b>{{ project.ecosystems ?? 0 }}</b> ecosystems</span><span><b>{{ project.plans ?? 0 }}</b> plans</span><span><b>{{ project.features ?? 0 }}</b> features</span></div>
          <span v-if="project.builtIn" class="project-builtin">built-in</span>
          <button v-else class="project-delete" type="button" title="Remove project" @click.stop="askRemove(project)"><AppIcon name="minus" :size="12" /></button>
        </article>
      </div>
    </section>
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>local projects</span><span class="footer-spacer"></span><span class="mono">projects</span></footer>
  </div>

  <dialog ref="addDialog" class="create-dialog add-project-dialog">
    <form class="create-dialog-body" @submit.prevent="addProject">
      <div class="create-dialog-head"><div><div class="eyebrow accent">PROJECT / ADD</div><h2>Add project</h2></div><button class="icon-button" type="button" @click="addDialog?.close()"><AppIcon name="x" /></button></div>
      <div class="create-field"><label>Integration type<select v-model="type"><option value="git">GitLab repository</option><option value="local">Local folder</option></select></label></div>
      <template v-if="type === 'git'">
        <div class="create-field"><label>Repository URL<input v-model="url" placeholder="http://host.docker.internal:8929/lab/project.git"></label></div>
        <div class="create-field"><label>Access token<input v-model="token" type="password" placeholder="GitLab personal access token"></label></div>
        <div class="create-field"><label>Branch<input v-model="branch" placeholder="main"></label></div>
        <p class="add-local-copy">Project name and radar path are read from <code>radar-config.yaml</code>. <code>localhost</code> is mapped to <code>host.docker.internal</code> automatically.</p>
      </template>
      <div v-else class="add-local-copy"><p>Local projects are attached from a folder already shared with Docker. Mount it from the radar repository, then reload:</p><code class="add-local-command">./start-cli.sh project attach /path/to/project</code></div>
      <div v-if="addError" class="page-error">{{ addError }}</div>
      <div class="create-actions"><button class="btn btn-ghost" type="button" @click="addDialog?.close()">Cancel</button><button v-if="type === 'git'" class="btn btn-primary" type="submit" :disabled="busy">{{ busy ? 'Checking out…' : 'Create project' }}</button></div>
    </form>
  </dialog>

  <dialog ref="removeDialog" class="create-dialog confirm-dialog">
    <div class="create-dialog-body"><div class="create-dialog-head"><div><div class="eyebrow">REMOVE</div><h2>Remove project?</h2></div><button class="icon-button" type="button" @click="removeDialog?.close()"><AppIcon name="x" /></button></div><p class="confirm-copy">Remove <code>{{ pending?.name }}</code>? The linked desktop folder is not deleted.</p><div v-if="removeError" class="page-error">{{ removeError }}</div><div class="create-actions"><button class="btn btn-ghost" type="button" @click="removeDialog?.close()">Cancel</button><button class="btn btn-danger" type="button" @click="removeProject">Remove</button></div></div>
  </dialog>

  <dialog ref="missingDialog" class="create-dialog confirm-dialog">
    <div class="create-dialog-body"><div class="create-dialog-head"><div><div class="eyebrow">RADAR CONFIG</div><h2>Radar is not configured in this project</h2></div><button class="icon-button" type="button" @click="missingDialog?.close()"><AppIcon name="x" /></button></div><p class="confirm-copy">The repository has no <code>radar-config.yaml</code>. Initialize radar, commit and push the files before importing:</p><pre class="add-local-command"><code>cd /path/to/your-project
radar gitlab-init</code></pre><p class="add-local-copy">The command creates the config, one ecosystem, one plan and one feature. Commit and push, then try again.</p><div class="create-actions"><button class="btn btn-primary" type="button" @click="missingDialog?.close()">Got it</button></div></div>
  </dialog>
</template>
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { api, jsonRequest } from '../api/client'
import type { Project } from '../api/types'
const router = useRouter()
const projects = ref<Project[]>([])
const loading = ref(true)
const error = ref('')
const addError = ref('')
const removeError = ref('')
const busy = ref(false)
const type = ref('git')
const url = ref('')
const token = ref('')
const branch = ref('main')
const pending = ref<Project | null>(null)
const addDialog = ref<HTMLDialogElement | null>(null)
const removeDialog = ref<HTMLDialogElement | null>(null)
const missingDialog = ref<HTMLDialogElement | null>(null)
async function load() {
  loading.value = true; error.value = ''
  try { projects.value = await api<Project[]>('/api/projects') } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { loading.value = false }
}
function openProject(project: Project) { router.push({ path: '/project', query: { project: project.projectId || project.name } }) }
function openAdd() { url.value = ''; token.value = ''; branch.value = 'main'; addError.value = ''; addDialog.value?.showModal() }
async function addProject() {
  busy.value = true; addError.value = ''
  try {
    const response = await fetch('/api/projects/attachRemoteGitProject', jsonRequest({ url: url.value.trim(), token: token.value, branch: branch.value.trim() || 'main' }))
    const text = await response.text()
    if (!response.ok) throw new Error(text || `HTTP ${response.status}`)
    const project = JSON.parse(text) as Project
    addDialog.value?.close()
    router.push({ path: '/project', query: { project: project.name } })
  } catch (e) {
    const message = e instanceof Error ? e.message : String(e)
    if (/radar-config|radar project structure/i.test(message)) { addDialog.value?.close(); missingDialog.value?.showModal() }
    else addError.value = message
  } finally { busy.value = false }
}
function askRemove(project: Project) { pending.value = project; removeError.value = ''; removeDialog.value?.showModal() }
async function removeProject() {
  if (!pending.value) return
  try {
    const response = await fetch(`/api/projects/${encodeURIComponent(pending.value.id)}`, { method: 'DELETE' })
    if (!response.ok) throw new Error(`HTTP ${response.status}`)
    removeDialog.value?.close(); pending.value = null; await load()
  } catch (e) { removeError.value = e instanceof Error ? e.message : String(e) }
}
onMounted(load)
</script>

<style scoped>
.project-hero { max-width: 1000px; }
.project-hero .hero-actions { margin-left: auto; padding-bottom: 0; }
.project-hero .hero-actions .btn { height: 32px; padding: 0 10px; gap: 6px; font-size: 9.5px; }
.project-hero .hero-actions .btn .icon { width: 11px; height: 11px; }
@media (max-width: 760px) {
  .project-hero { max-width: none; }
  .project-hero .hero-actions { width: 100%; margin-left: 0; }
}
</style>
