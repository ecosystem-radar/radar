<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="content settings-content">
    <div class="settings-tabs" role="tablist"><button class="settings-tab" :class="{ active: tab === 'general' }" type="button" @click="tab = 'general'">General</button><button class="settings-tab" :class="{ active: tab === 'runners' }" type="button" @click="tab = 'runners'">Runners</button><button class="settings-tab" :class="{ active: tab === 'account' }" type="button" @click="tab = 'account'">Account</button><button class="settings-tab" :class="{ active: tab === 'editor' }" type="button" @click="tab = 'editor'">Editor themes</button><button class="settings-tab" :class="{ active: tab === 'appearance' }" type="button" @click="tab = 'appearance'">Appearance</button></div>
    <section v-show="tab === 'general'" class="settings-panel"><div class="eyebrow accent">GENERAL SETTINGS</div><h1>Radar workspace</h1><p class="settings-copy">Connection targets used by the control room and CLI.</p><div class="settings-grid"><div class="settings-card"><span>Core facade</span><code>http://localhost:8090</code></div><div class="settings-card"><span>Tests API</span><code>http://localhost:8092/tests-api</code></div><div class="settings-card"><span>Ecosystem API</span><code>http://localhost:8092/launcher-api</code></div><div class="settings-card wide"><span>Project storage</span><code>radar_projects Docker volume</code></div></div><label class="settings-preference"><input v-model="autoMerge" type="checkbox" :disabled="savingAutoMerge || !preferences" @change="saveAutoMerge"><span><strong>Auto-merge merge requests</strong><small>Default for new branches. A GitLab merge request merges automatically when the pipeline succeeds.</small></span></label><div v-if="autoMergeError" class="page-error">{{ autoMergeError }}</div><p class="settings-note">Import projects from GitLab on the Projects page.</p></section>
    <section v-show="tab === 'runners'"><RunnersPanel /></section>
    <section v-show="tab === 'account'" class="settings-panel"><div class="eyebrow accent">ACCOUNT SETTINGS</div><h1>Profile</h1><p class="settings-copy">Organization and user information for the active session.</p><div class="settings-grid"><div class="settings-card"><span>User</span><strong>{{ session?.userName || 'n/a' }}</strong></div><div class="settings-card"><span>Email</span><code>{{ session?.email || 'n/a' }}</code></div><div class="settings-card"><span>Organization</span><strong>{{ session?.organizationName || 'n/a' }}</strong></div><div class="settings-card"><span>Organization ID</span><code>{{ session?.organizationId || 'n/a' }}</code></div></div><div class="settings-account-actions"><button v-if="session?.authenticated" class="btn btn-ghost" type="button" @click="logout">Log out</button></div></section>
    <section v-show="tab === 'appearance'" class="settings-panel">
      <div class="eyebrow accent">INTERFACE THEME</div>
      <h1>Current theme</h1>
      <p class="settings-copy">Choose the appearance of the Radar control room itself. This does not change the editor syntax theme.</p>
      <div class="ui-theme-grid">
        <button class="ui-theme-card" :class="{ active: uiTheme === 'dark' }" type="button" @click="setUiTheme('dark')"><span class="ui-theme-swatch ui-theme-dark"><i></i><i></i><i></i></span><strong>Dark</strong><small>Deep blue control room</small></button>
        <button class="ui-theme-card" :class="{ active: uiTheme === 'light' }" type="button" @click="setUiTheme('light')"><span class="ui-theme-swatch ui-theme-light"><i></i><i></i><i></i></span><strong>Light</strong><small>Bright workspace</small></button>
      </div>
      <p class="settings-note">The choice is saved in this browser.</p>
    </section>
    <section v-show="tab === 'editor'"><EditorThemesPanel /></section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>settings</span><span class="footer-spacer"></span><span class="mono">profile</span></footer>
  </div>
</template>
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../api/client'
import { loadAuth, logout as signOut } from '../api/auth'
import { getUserSettings, saveUserSettings } from '../api/catalog'
import type { UserSettings } from '../api/types'
import EditorThemesPanel from '../components/EditorThemesPanel.vue'
import RunnersPanel from '../components/RunnersPanel.vue'
import { setUiTheme, uiTheme } from '../ui/theme'
interface Session { userName?: string; email?: string; organizationName?: string; organizationId?: string; authenticated?: boolean }
const route = useRoute()
const initialTab = String(route.query.tab || '')
const tab = ref<'general' | 'runners' | 'account' | 'editor' | 'appearance'>(initialTab === 'editor' || initialTab === 'runners' || initialTab === 'account' || initialTab === 'appearance' ? initialTab : 'general')
const session = ref<Session | null>(null)
const error = ref('')
const preferences = ref<UserSettings | null>(null)
const autoMerge = ref(false)
const savingAutoMerge = ref(false)
const autoMergeError = ref('')
async function load() {
  await loadAuth()
  try { session.value = await api<Session>('/api/auth/status') } catch { session.value = null }
  try {
    preferences.value = await getUserSettings()
    autoMerge.value = Boolean(preferences.value.autoMergeMergeRequests)
  } catch { preferences.value = null }
}
async function saveAutoMerge() {
  if (!preferences.value || savingAutoMerge.value) return
  const previous = !autoMerge.value
  autoMergeError.value = ''
  savingAutoMerge.value = true
  try {
    preferences.value = await saveUserSettings({ ...preferences.value, autoMergeMergeRequests: autoMerge.value })
  } catch (cause) {
    autoMerge.value = previous
    autoMergeError.value = cause instanceof Error ? cause.message : String(cause)
  } finally {
    savingAutoMerge.value = false
  }
}
async function logout() { await signOut(); await load() }
onMounted(load)
</script>
<style scoped>
.settings-preference { display: flex; align-items: flex-start; gap: 10px; margin-top: 18px; padding: 12px 14px; border: 1px solid var(--line-soft); border-radius: 8px; background: var(--panel); cursor: pointer; }
.settings-preference input { margin-top: 2px; accent-color: var(--accent); }
.settings-preference span { display: grid; gap: 4px; }
.settings-preference strong { color: var(--text); font-size: 11px; }
.settings-preference small { color: var(--muted); font-size: 9px; line-height: 1.45; }
.ui-theme-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; max-width: 620px; }
.ui-theme-card { display: grid; gap: 8px; padding: 12px; border: 1px solid var(--line); border-radius: 10px; background: var(--panel); color: var(--text-2); text-align: left; cursor: pointer; }
.ui-theme-card:hover { border-color: var(--line-strong); }
.ui-theme-card.active { border-color: rgba(76, 158, 255, .55); box-shadow: 0 0 0 1px rgba(76, 158, 255, .25); }
.ui-theme-card strong { color: var(--text); font-size: 12px; }
.ui-theme-card small { color: var(--muted); font-size: 9px; }
.ui-theme-swatch { display: grid; grid-template-columns: 1fr 2fr; grid-template-rows: 1fr 1fr; gap: 4px; height: 76px; padding: 6px; border-radius: 6px; border: 1px solid var(--line); overflow: hidden; }
.ui-theme-swatch i { display: block; border-radius: 2px; background: currentColor; opacity: .9; }
.ui-theme-swatch i:first-child { grid-row: 1 / 3; opacity: .55; }
.ui-theme-dark { background: #080e18; color: #7b8da5; }
.ui-theme-light { background: #f4f7fb; color: #9badc1; }
</style>
