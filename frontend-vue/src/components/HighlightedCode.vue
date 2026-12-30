<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template><code class="radar-highlighted-code" v-html="markup"></code></template>
<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { languageForPath, tokenize } from '../editor/tokenize'
import { scopeClass } from '../editor/scopes'
import { loadEditorTheme } from '../editor/theme'

const props = withDefaults(defineProps<{ code: string; path?: string }>(), { path: 'step.rfl' })

function escapeHtml(value: string) {
  return value.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}

const markup = computed(() => {
  const source = props.code || ''
  const tokens = tokenize(source, languageForPath(props.path))
  const parts: string[] = []
  let cursor = 0
  for (const item of tokens) {
    if (item.from > cursor) parts.push(escapeHtml(source.slice(cursor, item.from)))
    parts.push(`<span class="${scopeClass(item.scope)}">${escapeHtml(source.slice(item.from, item.to))}</span>`)
    cursor = item.to
  }
  if (cursor < source.length) parts.push(escapeHtml(source.slice(cursor)))
  return parts.join('')
})

onMounted(() => { void loadEditorTheme() })
</script>
