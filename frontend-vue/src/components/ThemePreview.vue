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
  <div class="theme-preview">
    <div class="theme-preview-tabs"><button v-for="sample in samples" :key="sample.key" class="settings-tab" :class="{ active: sampleKey === sample.key }" type="button" @click="sampleKey = sample.key">{{ sample.label }}</button></div>
    <pre class="theme-preview-code" :style="{ background: base.background, color: base.foreground }"><template v-for="(segment, index) in segments" :key="index"><span :style="segment.style">{{ segment.text }}</span></template></pre>
  </div>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { tokenize, type TokenizerKey } from '../editor/tokenize'
import { styleForScope, type EditorTheme } from '../editor/theme'

const props = defineProps<{ theme: EditorTheme | null }>()
const sampleKey = ref<TokenizerKey>('rfl')
const samples: Array<{ key: TokenizerKey; label: string; code: string }> = [
  { key: 'rfl', label: 'RFL', code: `import radar.core.http.get@1.0.0\nFeature: billing-service REST service\n  Verify that the billing-service REST service answers hello world.\n\nAliases:\n  rest: 'http://billing-service-rest'\n\nScenario: REST service answers hello world\n  Given Send HTTP GET request to '$rest/hello'\n  Then HTTP response status equals '200'\n  Then Response body has field 'message' equal to 'hello world'` },
  { key: 'json', label: 'JSON', code: `{\n  "name": "billing-service",\n  "port": 8000,\n  "enabled": true,\n  "tags": ["rest", "api"]\n}` },
  { key: 'yaml', label: 'YAML', code: `name: billing-service\nport: 8000\nenabled: true\nlabels:\n  team: platform\n  tier: backend` },
  { key: 'python', label: 'Python', code: `import json\n\ndef handler(request: dict) -> dict:\n    # answer the health probe\n    return {"status": "ok", "port": 8000}\n` },
  { key: 'plain', label: 'TXT', code: `Radar control room\n\nPlain text has no syntax tokens.\nTheme base colors still apply.` }
]
const base = computed(() => ({ ...{ background: '#101820', foreground: '#dbe7f7' }, ...(props.theme?.definition?.base || {}) }))
const segments = computed(() => {
  const sample = samples.find((item) => item.key === sampleKey.value) || samples[0]
  if (sample.key === 'plain') return [{ text: sample.code, style: {} }]
  const tokens = tokenize(sample.code, sample.key)
  const result: Array<{ text: string; style: Record<string, string> }> = []
  let cursor = 0
  for (const token of tokens) {
    if (token.from > cursor) result.push({ text: sample.code.slice(cursor, token.from), style: {} })
    const rule = styleForScope(props.theme, token.scope)
    const style: Record<string, string> = {}
    if (rule?.foreground) style.color = rule.foreground
    if (rule?.background) style.background = rule.background
    if (rule?.fontStyle?.includes('italic')) style.fontStyle = 'italic'
    if (rule?.fontStyle?.includes('bold')) style.fontWeight = '700'
    if (rule?.fontStyle?.includes('underline')) style.textDecoration = 'underline'
    result.push({ text: sample.code.slice(token.from, token.to), style })
    cursor = token.to
  }
  if (cursor < sample.code.length) result.push({ text: sample.code.slice(cursor), style: {} })
  return result
})
</script>
<style scoped>
.theme-preview { margin-top: 14px; border: 1px solid var(--line-soft); border-radius: 9px; overflow: hidden; }
.theme-preview-tabs { display: flex; gap: 3px; padding: 8px 10px; border-bottom: 1px solid var(--line-soft); background: rgba(4, 9, 16, .24); }
.theme-preview-code { margin: 0; padding: 14px 16px; min-height: 210px; overflow: auto; font-family: var(--mono); font-size: 11px; line-height: 1.7; white-space: pre-wrap; }
</style>
