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
import { Compartment, EditorState, StateEffect, StateField } from '@codemirror/state'
import { foldEffect, foldService } from '@codemirror/language'
import { Decoration, EditorView, ViewPlugin, type DecorationSet, type ViewUpdate } from '@codemirror/view'
import { languageForPath, tokenize } from '../editor/tokenize'
import { scopeClass, type SyntaxToken } from '../editor/scopes'
import { loadEditorTheme } from '../editor/theme'

const props = withDefaults(defineProps<{ modelValue: string; path?: string; readonly?: boolean; line?: number }>(), { path: '', readonly: false, line: 0 })
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()
const host = ref<HTMLElement | null>(null)
let view: EditorView | null = null
let pendingLine = false
let revealFrame: number | null = null
let highlightTimer: ReturnType<typeof setTimeout> | null = null
const readonlyCompartment = new Compartment()
const setStepLineHighlight = StateEffect.define<number | null>()
const stepLineHighlight = StateField.define<DecorationSet>({
  create: () => Decoration.none,
  update(value, transaction) {
    let next = value.map(transaction.changes)
    for (const effect of transaction.effects) {
      if (!effect.is(setStepLineHighlight)) continue
      next = effect.value == null
        ? Decoration.none
        : Decoration.set([Decoration.line({ class: 'cm-step-line-highlight' }).range(effect.value)])
    }
    return next
  },
  provide: (field) => EditorView.decorations.from(field)
})
const AUTO_FOLD_MIN_LINES = 5
const HASH_COMMENT_LANGUAGES = new Set([
  'rfl', 'yaml', 'python', 'shell', 'toml', 'dockerfile', 'properties', 'ini', 'ruby', 'php', 'plain'
])

function readonlyExtensions(readonly: boolean) {
  return [EditorState.readOnly.of(readonly), EditorView.editable.of(!readonly)]
}

function supportsHashComments() {
  return HASH_COMMENT_LANGUAGES.has(languageForPath(props.path))
}

function isHashComment(text: string) {
  const trimmed = text.trim()
  return trimmed.startsWith('#') && !trimmed.startsWith('#!')
}

function commentBlockAt(state: EditorState, lineStart: number) {
  if (!supportsHashComments()) return null
  const first = state.doc.lineAt(lineStart)
  if (!isHashComment(first.text)) return null
  if (first.number > 1 && isHashComment(state.doc.line(first.number - 1).text)) return null
  let last = first
  for (let number = first.number + 1; number <= state.doc.lines; number++) {
    const line = state.doc.line(number)
    if (!isHashComment(line.text)) break
    last = line
  }
  return last.number > first.number
    ? { from: first.to, to: last.to, lines: last.number - first.number + 1 }
    : null
}

function commentBlockFolding() {
  return foldService.of((state, lineStart) => {
    const block = commentBlockAt(state, lineStart)
    return block ? { from: block.from, to: block.to } : null
  })
}

function autoFoldCommentBlocks() {
  if (!view) return
  const effects = []
  for (let number = 1; number <= view.state.doc.lines; number++) {
    const line = view.state.doc.line(number)
    if (!isHashComment(line.text)) continue
    const block = commentBlockAt(view.state, line.from)
    if (!block) continue
    if (block.lines >= AUTO_FOLD_MIN_LINES) effects.push(foldEffect.of({ from: block.from, to: block.to }))
    number += block.lines - 1
  }
  if (effects.length) view.dispatch({ effects })
}

function editorExtensions() {
  return [
    basicSetup,
    highlighter(),
    stepLineHighlight,
    editorTheme,
    EditorView.lineWrapping,
    commentBlockFolding(),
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
  // The selection layer sits behind line backgrounds; keep the active line translucent so selection remains visible.
  '.cm-activeLine': { backgroundColor: 'color-mix(in srgb, var(--editor-line-highlight) 55%, transparent)' },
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
  // basicSetup highlights other occurrences of a selection; those squares can look like a second selection.
  '.cm-selectionMatch, .cm-selectionMatch-main': { backgroundColor: 'transparent' },
  '.cm-cursor': { borderLeftColor: 'var(--editor-caret)' },
  '&.cm-focused': { outline: 'none' },
  '.cm-scroller': { fontFamily: 'var(--mono)', lineHeight: '1.75' }
})

function revealLine() {
  if (!view || !pendingLine || !props.line) return
  if (view.state.doc.length === 0) return
  const number = Math.max(1, Math.min(props.line, view.state.doc.lines))
  const target = view.state.doc.line(number)
  view.dispatch({
    selection: { anchor: target.from },
    effects: [
      EditorView.scrollIntoView(target.from, { y: 'start', yMargin: 32 }),
      setStepLineHighlight.of(target.from)
    ]
  })
  view.focus()
  pendingLine = false
  if (highlightTimer !== null) clearTimeout(highlightTimer)
  highlightTimer = setTimeout(() => {
    highlightTimer = null
    if (view) view.dispatch({ effects: setStepLineHighlight.of(null) })
  }, 1000)
}

function scheduleReveal() {
  if (!view || !pendingLine || !props.line) return
  if (revealFrame !== null) cancelAnimationFrame(revealFrame)
  revealFrame = requestAnimationFrame(() => {
    revealFrame = null
    revealLine()
  })
}

function create() {
  if (!host.value) return
  view = new EditorView({
    state: EditorState.create({
      doc: props.modelValue,
      extensions: editorExtensions()
    }),
    parent: host.value
  })
  autoFoldCommentBlocks()
  pendingLine = props.line > 0
  scheduleReveal()
}

onMounted(async () => {
  await loadEditorTheme()
  create()
})

watch(() => props.modelValue, (value) => {
  if (view && view.state.doc.toString() !== value) {
    view.dispatch({ changes: { from: 0, to: view.state.doc.length, insert: value } })
    autoFoldCommentBlocks()
  }
  if (pendingLine) scheduleReveal()
})

watch(() => props.path, () => {
  if (view) {
    view.setState(EditorState.create({
      doc: view.state.doc.toString(),
      extensions: editorExtensions()
    }))
    autoFoldCommentBlocks()
    pendingLine = props.line > 0
    if (pendingLine) scheduleReveal()
  }
})

watch(() => props.readonly, (readonly) => {
  if (view) view.dispatch({ effects: readonlyCompartment.reconfigure(readonlyExtensions(readonly)) })
})

watch(() => props.line, (line) => {
  pendingLine = line > 0
  if (pendingLine) scheduleReveal()
})

onBeforeUnmount(() => {
  if (revealFrame !== null) cancelAnimationFrame(revealFrame)
  revealFrame = null
  if (highlightTimer !== null) clearTimeout(highlightTimer)
  highlightTimer = null
  view?.destroy()
  view = null
})
</script>
<style>
.radar-code-editor { min-height: min(62vh, 680px); background: var(--editor-background); }
.radar-code-editor .cm-editor { min-height: min(62vh, 680px); background: var(--editor-background); }
.radar-code-editor .cm-scroller { overflow: auto; }
@keyframes radar-step-line-highlight {
  0% { background-color: rgba(196, 62, 82, .32); box-shadow: inset 2px 0 0 rgba(196, 62, 82, .62); }
  20% { background-color: rgba(196, 62, 82, .24); }
  100% { background-color: transparent; box-shadow: inset 2px 0 0 transparent; }
}
.radar-code-editor .cm-line.cm-step-line-highlight { animation: radar-step-line-highlight 1s ease-out; }
</style>
