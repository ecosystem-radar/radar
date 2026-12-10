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
  <section class="settings-panel">
    <div class="eyebrow accent">EDITOR THEMES</div>
    <div class="editor-theme-heading"><div><h1>Editor themes</h1><p class="settings-copy">One global theme styles every file type. Tokenizers provide TextMate scopes; themes map those scopes to colors.</p></div><button class="btn btn-primary" type="button" @click="openCreate"><AppIcon name="plus" :size="12" /><span>New theme</span></button></div>
    <div v-if="error" class="page-error">{{ error }}</div>
    <div class="editor-theme-list">
      <article v-for="theme in themes" :key="theme.id" class="editor-theme-row" :class="{ 'is-active': theme.id === activeId, 'is-preview': theme.id === previewId }">
        <div class="editor-theme-mark" :style="{ background: theme.definition.base?.background, color: theme.definition.base?.foreground, borderColor: theme.definition.base?.border }">Aa</div>
        <div class="editor-theme-copy"><strong>{{ theme.name }}</strong><span>{{ theme.appearance }} · {{ theme.builtin ? 'built-in' : 'custom' }}</span></div>
        <span v-if="theme.id === activeId" class="soft-pill">active</span>
        <button class="btn btn-ghost btn-small" type="button" @click="previewId = theme.id">Preview</button>
        <button class="btn btn-ghost btn-small" type="button" :disabled="theme.id === activeId || busy" @click="activate(theme)">Use</button>
        <button v-if="!theme.builtin" class="btn btn-ghost btn-small" type="button" @click="openEdit(theme)">Edit</button>
        <button v-if="!theme.builtin" class="btn btn-ghost btn-small danger" type="button" @click="remove(theme)">Delete</button>
      </article>
      <div v-if="!themes.length && !loading" class="vue-empty">No editor themes yet.</div>
    </div>
    <div class="editor-language-list"><span class="eyebrow">LANGUAGES</span><div class="editor-language-chips"><button v-for="language in languages" :key="language.id" class="soft-pill editor-language-chip" :class="{ 'is-active': previewLanguageId === language.id }" type="button" @click="previewLanguageId = language.id; previewLanguage = language.tokenizerKey as TokenizerKey">{{ language.name }} · {{ language.extensions.join(', ') }}</button></div></div>
    <ThemePreview :theme="previewTheme" :language="previewLanguage" />
  </section>
  <dialog ref="dialog" class="create-dialog editor-theme-dialog">
    <div class="create-dialog-body">
      <div class="create-dialog-head"><div><div class="eyebrow">EDITOR THEME</div><h2>{{ editing ? 'Edit theme' : 'New theme' }}</h2></div><button class="icon-button" type="button" @click="dialog?.close()"><AppIcon name="x" /></button></div>
      <div class="vue-form" style="padding:0"><label>Name<input v-model="form.name" autocomplete="off"></label><label>Appearance<select v-model="form.appearance"><option value="dark">dark</option><option value="light">light</option></select></label></div>
      <div class="editor-theme-base-grid"><label v-for="color in baseColors" :key="color.key" class="editor-theme-color"><span>{{ color.label }}</span><input v-model="form.base[color.key]" type="text" :placeholder="color.fallback"><input v-model="form.base[color.key]" type="color"></label></div>
      <label class="editor-theme-json"><span>Rules JSON</span><textarea v-model="definitionText" spellcheck="false" rows="13"></textarea></label>
      <div v-if="formError" class="page-error">{{ formError }}</div>
      <div class="create-actions"><button class="btn btn-ghost" type="button" @click="dialog?.close()">Cancel</button><button class="btn btn-primary" type="button" :disabled="busy" @click="save">{{ busy ? 'Saving…' : 'Save theme' }}</button></div>
    </div>
  </dialog>
</template>
<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import AppIcon from './AppIcon.vue'
import ThemePreview from './ThemePreview.vue'
import { api, jsonRequest } from '../api/client'
import { refreshEditorTheme, type EditorLanguage, type EditorTheme, type EditorThemeDefinition } from '../editor/theme'
import type { TokenizerKey } from '../editor/tokenize'

const themes = ref<EditorTheme[]>([])
const languages = ref<EditorLanguage[]>([])
const activeId = ref('')
const previewId = ref('')
const previewLanguage = ref<TokenizerKey>('rfl')
const previewLanguageId = ref('rfl')
const editing = ref<EditorTheme | null>(null)
const dialog = ref<HTMLDialogElement | null>(null)
const definitionText = ref('')
const error = ref('')
const formError = ref('')
const busy = ref(false)
const loading = ref(false)
const baseColors = [
  { key: 'background', label: 'Background', fallback: '#101820' },
  { key: 'foreground', label: 'Foreground', fallback: '#dbe7f7' },
  { key: 'caret', label: 'Caret', fallback: '#7dc8ff' },
  { key: 'selection', label: 'Selection', fallback: '#1f3a5c' },
  { key: 'lineHighlight', label: 'Line highlight', fallback: '#132334' },
  { key: 'gutterBackground', label: 'Gutter background', fallback: '#0c141e' },
  { key: 'gutterForeground', label: 'Gutter foreground', fallback: '#4b6079' },
  { key: 'border', label: 'Border', fallback: '#1d2c40' }
]
const form = reactive<{ name: string; appearance: 'dark' | 'light'; definition: EditorThemeDefinition; base: Record<string, string> }>({ name: '', appearance: 'dark', definition: { schemaVersion: 1, base: {}, rules: [] }, base: {} })
const previewTheme = computed<EditorTheme | null>(() => {
  try {
    const definition = JSON.parse(definitionText.value)
    return dialog.value?.open ? { ...(editing.value || { id: 'preview', slug: 'preview', builtin: false }), name: form.name || 'Preview', appearance: form.appearance, schemaVersion: 1, definition: { ...definition, base: { ...form.base } } } as EditorTheme : themes.value.find((theme) => theme.id === previewId.value) || themes.value.find((theme) => theme.id === activeId.value) || themes.value[0] || null
  } catch { return themes.value.find((theme) => theme.id === activeId.value) || themes.value[0] || null }
})
async function load() {
  loading.value = true; error.value = ''
  try {
    themes.value = await api<EditorTheme[]>('/api/editor-themes')
    languages.value = await api<EditorLanguage[]>('/api/editor-languages')
    const active = await api<EditorTheme>('/api/editor-themes/active')
    activeId.value = active.id
    if (!previewId.value) previewId.value = active.id
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { loading.value = false }
}
function openCreate() {
  editing.value = null
  form.name = ''
  form.appearance = 'dark'
  form.definition = { schemaVersion: 1, base: {}, rules: [] }
  form.base = { background: '#101820', foreground: '#dbe7f7', caret: '#7dc8ff', selection: '#1f3a5c', lineHighlight: '#132334', gutterBackground: '#0c141e', gutterForeground: '#4b6079', border: '#1d2c40' }
  definitionText.value = JSON.stringify(form.definition.rules, null, 2)
  formError.value = ''
  nextTick(() => dialog.value?.showModal())
}
function openEdit(theme: EditorTheme) {
  editing.value = theme
  form.name = theme.name
  form.appearance = theme.appearance
  form.definition = JSON.parse(JSON.stringify(theme.definition))
  form.base = { ...(theme.definition.base || {}) } as Record<string, string>
  definitionText.value = JSON.stringify(theme.definition.rules || [], null, 2)
  formError.value = ''
  nextTick(() => dialog.value?.showModal())
}
async function save() {
  formError.value = ''
  if (!form.name.trim()) { formError.value = 'Theme name is required.'; return }
  let rules: unknown
  try { rules = JSON.parse(definitionText.value) } catch { formError.value = 'Rules must be valid JSON.'; return }
  if (!Array.isArray(rules)) { formError.value = 'Rules must be a JSON array.'; return }
  const definition = { ...form.definition, schemaVersion: 1, base: { ...form.base }, rules }
  busy.value = true
  try {
    if (editing.value) await api(`/api/editor-themes/${editing.value.id}`, jsonRequest({ name: form.name.trim(), appearance: form.appearance, definition }, 'PUT'))
    else await api('/api/editor-themes', jsonRequest({ name: form.name.trim(), appearance: form.appearance, definition }))
    dialog.value?.close(); await load(); await refreshEditorTheme()
  } catch (e) { formError.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
async function activate(theme: EditorTheme) {
  busy.value = true; error.value = ''
  try { await api('/api/editor-themes/active', jsonRequest({ themeId: theme.id }, 'PUT')); activeId.value = theme.id; previewId.value = theme.id; await refreshEditorTheme() }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
async function remove(theme: EditorTheme) {
  if (!window.confirm(`Delete theme "${theme.name}"?`)) return
  error.value = ''
  try { await api(`/api/editor-themes/${theme.id}`, { method: 'DELETE' }); await load() }
  catch (e) { error.value = e instanceof Error ? e.message : String(e) }
}
onMounted(load)
</script>
<style scoped>
.editor-theme-heading { display: flex; align-items: flex-start; justify-content: space-between; gap: 18px; }
.editor-theme-heading h1 { margin-bottom: 6px; }
.editor-theme-heading .settings-copy { padding: 0; margin: 0 0 18px; }
.editor-theme-list { display: grid; gap: 8px; }
.editor-theme-row { display: flex; align-items: center; gap: 10px; padding: 10px 12px; border: 1px solid var(--line-soft); border-radius: 8px; background: rgba(8, 14, 24, .32); }
.editor-theme-row.is-active { border-color: rgba(76, 158, 255, .32); background: rgba(76, 158, 255, .05); }
.editor-theme-row.is-preview { border-color: rgba(127, 212, 154, .3); }
.editor-theme-mark { width: 34px; height: 34px; display: grid; place-items: center; flex: none; border: 1px solid var(--line); border-radius: 7px; font-family: var(--mono); font-size: 12px; }
.editor-theme-copy { flex: 1; display: grid; gap: 3px; min-width: 0; }
.editor-theme-copy strong { font-size: 12px; }
.editor-theme-copy span { color: var(--muted); font-family: var(--mono); font-size: 8px; }
.btn-small { height: 27px; padding: 0 9px; font-size: 9px; }
.btn-small.danger { color: #ff9eac; }
.editor-language-list { display: grid; gap: 8px; margin: 20px 0 0; }
.editor-language-chips { display: flex; gap: 6px; flex-wrap: wrap; }
.editor-language-chip { border: 1px solid var(--line); background: transparent; cursor: pointer; font-family: var(--mono); }
.editor-language-chip:hover { color: var(--text-2); border-color: var(--line-strong); }
.editor-language-chip.is-active { color: #dceaff; border-color: rgba(76, 158, 255, .35); background: rgba(76, 158, 255, .12); }
.editor-theme-dialog { width: min(720px, calc(100vw - 32px)); }
.editor-theme-base-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; margin-top: 12px; }
.editor-theme-color { display: grid; grid-template-columns: 1fr 34px; gap: 5px 8px; color: var(--muted); font-size: 9px; }
.editor-theme-color span { grid-column: 1 / -1; }
.editor-theme-color input[type="text"] { height: 30px; }
.editor-theme-color input[type="color"] { width: 34px; height: 30px; padding: 2px; }
.editor-theme-json { display: grid; gap: 6px; margin-top: 12px; color: var(--muted); font-size: 9px; }
.editor-theme-json textarea { width: 100%; padding: 9px; border: 1px solid var(--line); border-radius: 6px; background: var(--surface-2); color: var(--text); font: 10px var(--mono); line-height: 1.5; resize: vertical; }
@media (max-width: 620px) { .editor-theme-row { flex-wrap: wrap; } .editor-theme-heading { flex-direction: column; } .editor-theme-base-grid { grid-template-columns: 1fr; } }
</style>
