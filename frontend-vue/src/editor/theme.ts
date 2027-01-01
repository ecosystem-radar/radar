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
import { api } from '../api/client'
import { SCOPES, scopeClass } from './scopes'

export interface EditorThemeBase {
  background?: string
  foreground?: string
  caret?: string
  selection?: string
  lineHighlight?: string
  gutterBackground?: string
  gutterForeground?: string
  border?: string
}

export interface EditorThemeRule {
  scope: string | string[]
  foreground?: string
  background?: string
  fontStyle?: string
}

export interface EditorThemeDefinition {
  schemaVersion: number
  base?: EditorThemeBase
  rules?: EditorThemeRule[]
}

export interface EditorTheme {
  id: string
  name: string
  slug: string
  appearance: 'dark' | 'light'
  schemaVersion: number
  definition: EditorThemeDefinition
  builtin: boolean
  createdAt?: string
  updatedAt?: string
}

export interface EditorLanguage {
  id: string
  name: string
  extensions: string[]
  tokenizerKey: string
}

export const activeEditorTheme = ref<EditorTheme | null>(null)
let loadPromise: Promise<EditorTheme | null> | null = null
let remoteThemeEnabled = true

export function setEditorThemeLoading(enabled: boolean) {
  remoteThemeEnabled = enabled
}

const DEFAULTS: Required<EditorThemeBase> = {
  background: '#101820',
  foreground: '#dbe7f7',
  caret: '#7dc8ff',
  selection: '#2f6398',
  lineHighlight: '#132334',
  gutterBackground: '#0c141e',
  gutterForeground: '#4b6079',
  border: '#1d2c40'
}

function scopesOf(rule: EditorThemeRule): string[] {
  return Array.isArray(rule.scope) ? rule.scope : [rule.scope]
}

export function styleForScope(theme: EditorTheme | null, scope: string): EditorThemeRule | null {
  if (!theme?.definition?.rules) return null
  let best: EditorThemeRule | null = null
  let bestMatch = -1
  for (const rule of theme.definition.rules) {
    for (const candidate of scopesOf(rule)) {
      if (candidate === scope || scope.startsWith(`${candidate}.`)) {
        if (candidate.length >= bestMatch) {
          best = rule
          bestMatch = candidate.length
        }
      }
    }
  }
  return best
}

function ruleCss(style: EditorThemeRule | null): string {
  if (!style) return ''
  const declarations: string[] = []
  if (style.foreground) declarations.push(`color:${style.foreground}`)
  if (style.background) declarations.push(`background-color:${style.background}`)
  const fontStyle = (style.fontStyle || '').toLowerCase()
  if (fontStyle.includes('italic')) declarations.push('font-style:italic')
  if (fontStyle.includes('bold')) declarations.push('font-weight:700')
  if (fontStyle.includes('underline')) declarations.push('text-decoration:underline')
  return declarations.join(';')
}

function applyCssVariables(base: Required<EditorThemeBase>) {
  const root = document.documentElement
  root.style.setProperty('--editor-background', base.background)
  root.style.setProperty('--editor-foreground', base.foreground)
  root.style.setProperty('--editor-caret', base.caret)
  root.style.setProperty('--editor-selection', base.selection)
  root.style.setProperty('--editor-line-highlight', base.lineHighlight)
  root.style.setProperty('--editor-gutter-background', base.gutterBackground)
  root.style.setProperty('--editor-gutter-foreground', base.gutterForeground)
  root.style.setProperty('--editor-border', base.border)
}

function applyScopeCss(theme: EditorTheme | null) {
  let element = document.getElementById('radar-editor-scope-theme') as HTMLStyleElement | null
  if (!element) {
    element = document.createElement('style')
    element.id = 'radar-editor-scope-theme'
    document.head.appendChild(element)
  }
  const scopes = new Set<string>(SCOPES)
  for (const rule of theme?.definition?.rules || []) {
    for (const scope of scopesOf(rule)) scopes.add(scope)
  }
  const rules: string[] = []
  for (const scope of scopes) {
    const css = ruleCss(styleForScope(theme, scope))
    if (css) rules.push(`.${scopeClass(scope)}{${css}}`)
  }
  element.textContent = rules.join('\n')
}

export function applyEditorTheme(theme: EditorTheme | null) {
  activeEditorTheme.value = theme
  const base = { ...DEFAULTS, ...(theme?.definition?.base || {}) }
  applyCssVariables(base)
  applyScopeCss(theme)
}

export async function loadEditorTheme(force = false): Promise<EditorTheme | null> {
  if (!remoteThemeEnabled) {
    if (!activeEditorTheme.value) applyEditorTheme(null)
    return activeEditorTheme.value
  }
  if (!force && activeEditorTheme.value) return activeEditorTheme.value
  if (loadPromise) return loadPromise
  loadPromise = api<EditorTheme>('/api/editor-themes/active')
    .then((theme) => { applyEditorTheme(theme); return theme })
    .catch(() => { applyEditorTheme(null); return null })
    .finally(() => { loadPromise = null })
  return loadPromise
}

export async function refreshEditorTheme(): Promise<EditorTheme | null> {
  return loadEditorTheme(true)
}
