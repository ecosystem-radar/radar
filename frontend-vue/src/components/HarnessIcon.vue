<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <span class="harness-icon" :style="{ width: `${size}px`, height: `${size}px`, background: icon.background }" aria-hidden="true" v-html="icon.svg" />
</template>
<script setup lang="ts">
import { computed } from 'vue'
const props = withDefaults(defineProps<{ name: string; size?: number }>(), { size: 32 })
interface Logo { background: string; svg: string }
const logos: Record<string, Logo> = {
  'claude-code': {
    background: 'linear-gradient(135deg, #f3c6ad, #d97757)',
    svg: '<svg viewBox="0 0 24 24" width="62%" height="62%" fill="none"><path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z" fill="#fff"/><path d="M18.4 16l.7 2 2 .7-2 .7-.7 2-.7-2-2-.7 2-.7z" fill="#fff" opacity=".85"/></svg>',
  },
  cursor: {
    background: 'linear-gradient(135deg, #2c3549, #6b78ff)',
    svg: '<svg viewBox="0 0 24 24" width="62%" height="62%" fill="none"><path d="M6.2 3.8l12.6 8-6 1.4-2.5 5.5z" fill="#fff"/><path d="M12 12.8l6.8-1L13 20z" fill="#fff" opacity=".55"/></svg>',
  },
  codex: {
    background: 'linear-gradient(135deg, #103f3b, #20b486)',
    svg: '<svg viewBox="0 0 24 24" width="62%" height="62%" fill="none"><path d="M12 3l7.4 4.2v9.6L12 21l-7.4-4.2V7.2z" stroke="#fff" stroke-width="1.5"/><path d="M12 7.5l4 2.3v4.4l-4 2.3-4-2.3V9.8z" fill="#fff" opacity=".8"/></svg>',
  },
  vscode: {
    background: 'linear-gradient(135deg, #007acc, #3aa0ff)',
    svg: '<svg viewBox="0 0 24 24" width="64%" height="64%" fill="none"><path d="M8.2 4.5l7.6-2v19l-7.6-2-3.8-3 7 1.1V8.4l-7 1.1z" fill="#fff" opacity=".95"/></svg>',
  },
  'claude-desktop': {
    background: 'linear-gradient(135deg, #f4e8dc, #dfb18e)',
    svg: '<svg viewBox="0 0 24 24" width="64%" height="64%" fill="none"><path d="M5 5.5h14v10.2H9.2L5 19z" fill="#9c5e45"/><path d="M11.7 8.1l1 2.5 2.5 1-2.5 1-1 2.5-1-2.5-2.5-1 2.5-1z" fill="#fff"/></svg>',
  },
  'deepseek-harness': {
    background: 'linear-gradient(135deg, #3e5cff, #7d5cff)',
    svg: '<svg viewBox="0 0 24 24" width="64%" height="64%" fill="none"><path d="M3.5 14.6c2.2-4.7 5.4-4.7 7.1 0 1.8-4.7 5-4.7 7.2 0v3.2H3.5z" fill="#fff"/><circle cx="19" cy="7.2" r="1.7" fill="#fff"/><path d="M15.8 6.9l2.2-2.4" stroke="#fff" stroke-width="1.5" stroke-linecap="round"/></svg>',
  },
  other: {
    background: 'linear-gradient(135deg, #7448d6, #b195ff)',
    svg: '<svg viewBox="0 0 24 24" width="64%" height="64%" fill="none"><circle cx="6" cy="16.5" r="2.1" fill="#fff"/><circle cx="18" cy="7" r="2.1" fill="#fff"/><circle cx="18.5" cy="17.5" r="2.1" fill="#fff"/><path d="M8 15.5l7.9-6.6M15.8 8.2l2.5 7M8.2 16.5l8.2 1" stroke="#fff" stroke-width="1.5" stroke-linecap="round"/></svg>',
  },
}
const icon = computed(() => logos[props.name] || logos.other)
</script>
<style scoped>
.harness-icon { display: inline-grid; flex: none; place-items: center; border-radius: 30%; box-shadow: inset 0 1px 0 rgba(255, 255, 255, .28), 0 8px 18px -10px rgba(0, 0, 0, .85); }
.harness-icon :deep(svg) { display: block; }
</style>
