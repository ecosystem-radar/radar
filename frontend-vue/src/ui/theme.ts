/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import { ref } from 'vue'
import { api, jsonRequest } from '../api/client'
import { refreshEditorTheme, type EditorTheme } from '../editor/theme'

export type UiTheme = 'dark' | 'light'
const STORAGE_KEY = 'radar.vue.ui.theme'

function stored(): UiTheme {
  try {
    return localStorage.getItem(STORAGE_KEY) === 'light' ? 'light' : 'dark'
  } catch {
    return 'dark'
  }
}

export const uiTheme = ref<UiTheme>(stored())

export function applyUiTheme(theme: UiTheme) {
  document.documentElement.dataset.uiTheme = theme
  document.documentElement.style.colorScheme = theme
}

/**
 * Keeps the syntax editor in the same light/dark mode as the interface.
 * Custom themes with the matching appearance are preserved.
 */
export async function syncEditorTheme(theme: UiTheme) {
  try {
    const active = await api<EditorTheme>('/api/editor-themes/active')
    if (active.appearance === theme) return
    const themes = await api<EditorTheme[]>('/api/editor-themes')
    const target = themes.find((item) => item.builtin && item.appearance === theme)
    if (!target) return
    await api('/api/editor-themes/active', jsonRequest({ themeId: target.id }, 'PUT'))
    await refreshEditorTheme()
  } catch {
    // The editor keeps its current theme when the API is unavailable.
  }
}

export function setUiTheme(theme: UiTheme) {
  uiTheme.value = theme
  applyUiTheme(theme)
  try { localStorage.setItem(STORAGE_KEY, theme) } catch { /* storage unavailable */ }
  void syncEditorTheme(theme)
}

applyUiTheme(uiTheme.value)
