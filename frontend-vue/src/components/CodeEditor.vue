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
  <div ref="host" class="radar-code-editor"></div>
</template>
<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { basicSetup } from 'codemirror'
import { Compartment, EditorState } from '@codemirror/state'
import { foldService } from '@codemirror/language'
import { Decoration, EditorView, ViewPlugin, type DecorationSet, type ViewUpdate } from '@codemirror/view'
import { languageForPath, tokenize } from '../editor/tokenize'
import { scopeClass, type SyntaxToken } from '../editor/scopes'
import { loadEditorTheme } from '../editor/theme'

const props = withDefaults(defineProps<{ modelValue: string; path?: string; readonly?: boolean }>(), { path: '', readonly: false })
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()
const host = ref<HTMLElement | null>(null)
let view: EditorView | null = null
const readonlyCompartment = new Compartment()

function readonlyExtensions(readonly: boolean) {
  return [EditorState.readOnly.of(readonly), EditorView.editable.of(!readonly)]
}

function commentBlockFolding() {
  return foldService.of((state, lineStart) => {
    if (!/\.rfl$/i.test(props.path)) return null
    const first = state.doc.lineAt(lineStart)
    if (!first.text.trim().startsWith('#')) return null
    if (first.number > 1 && state.doc.line(first.number - 1).text.trim().startsWith('#')) return null
    let last = first
    for (let number = first.number + 1; number <= state.doc.lines; number++) {
      const line = state.doc.line(number)
      if (!line.text.trim().startsWith('#')) break
      last = line
    }
    return last.number > first.number ? { from: first.to, to: last.to } : null
  })
}

function editorExtensions() {
  return [
    basicSetup,
    highlighter(),
    editorTheme,
    EditorView.lineWrapping,
    ...(/\.rfl$/i.test(props.path) ? [commentBlockFolding()] : []),
    readonlyCompartment.of(readonlyExtensions(props.readonly)),
    EditorView.updateListener.of((update) => {
      if (update.docChanged) emit('update:modelValue', update.state.doc.toString())
    })
  ]
}

function decorations(tokens: SyntaxToken[]): DecorationSet {
  return Decoration.set(tokens.map((token) => Decoration.mark({ class: scopeClass(token.scope) }).range(token.from, token.to)), true)
}

function highlighter() {
  return ViewPlugin.fromClass(class {
    decorations: DecorationSet
    constructor(view: EditorView) { this.decorations = decorations(tokenize(view.state.doc.toString(), languageForPath(props.path))) }
    update(update: ViewUpdate) {
      if (update.docChanged) this.decorations = decorations(tokenize(update.state.doc.toString(), languageForPath(props.path)))
    }
  }, { decorations: (value) => value.decorations })
}

const editorTheme = EditorView.theme({
  '&': { backgroundColor: 'var(--editor-background)', color: 'var(--editor-foreground)', fontSize: '12px' },
  '.cm-content': { fontFamily: 'var(--mono)', caretColor: 'var(--editor-caret)', padding: '16px 18px' },
  '.cm-line': { padding: '0' },
  '.cm-gutters': { backgroundColor: 'var(--editor-gutter-background)', color: 'var(--editor-gutter-foreground)', border: '0', fontFamily: 'var(--mono)', fontSize: '9px' },
  '.cm-activeLine': { backgroundColor: 'var(--editor-line-highlight)' },
  '.cm-activeLineGutter': { backgroundColor: 'var(--editor-line-highlight)', color: 'var(--editor-foreground)' },
  '.cm-foldGutter .cm-gutterElement': { padding: '0 2px' },
  '.cm-foldGutter .cm-gutterElement span': {
    color: 'var(--editor-foreground)',
    fontSize: '18px',
    fontWeight: '800',
    lineHeight: '1'
  },
  '.cm-foldPlaceholder': {
    backgroundColor: 'rgba(255, 255, 255, .06)',
    border: '1px solid rgba(255, 255, 255, .12)',
    borderRadius: '3px',
    color: 'var(--editor-gutter-foreground)',
    fontSize: '11px',
    margin: '0 2px',
    padding: '0 3px'
  },
  '.cm-selectionBackground, ::selection': { backgroundColor: 'var(--editor-selection) !important' },
  '.cm-cursor': { borderLeftColor: 'var(--editor-caret)' },
  '&.cm-focused': { outline: 'none' },
  '.cm-scroller': { fontFamily: 'var(--mono)', lineHeight: '1.75' }
})

function create() {
  if (!host.value) return
  view = new EditorView({
    state: EditorState.create({
      doc: props.modelValue,
      extensions: editorExtensions()
    }),
    parent: host.value
  })
}

onMounted(async () => {
  await loadEditorTheme()
  create()
})

watch(() => props.modelValue, (value) => {
  if (view && view.state.doc.toString() !== value) {
    view.dispatch({ changes: { from: 0, to: view.state.doc.length, insert: value } })
  }
})

watch(() => props.path, () => {
  if (view) {
    view.setState(EditorState.create({
      doc: view.state.doc.toString(),
      extensions: editorExtensions()
    }))
  }
})

watch(() => props.readonly, (readonly) => {
  if (view) view.dispatch({ effects: readonlyCompartment.reconfigure(readonlyExtensions(readonly)) })
})

onBeforeUnmount(() => { view?.destroy(); view = null })
</script>
<style>
.radar-code-editor { min-height: min(62vh, 680px); background: var(--editor-background); }
.radar-code-editor .cm-editor { min-height: min(62vh, 680px); background: var(--editor-background); }
.radar-code-editor .cm-scroller { overflow: auto; }
</style>
