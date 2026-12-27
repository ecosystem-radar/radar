<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <span class="harness-icon" :style="{ width: `${size}px`, height: `${size}px`, background: icon.background }" aria-hidden="true">
    <img :src="icon.src" alt="" draggable="false" :style="{ padding: icon.padding }" />
  </span>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import claudeCode from '../assets/harness/claude-code.png'
import claudeDesktop from '../assets/harness/claude-desktop.png'
import cursor from '../assets/harness/cursor.png'
import codex from '../assets/harness/codex.png'
import vscode from '../assets/harness/vscode.png'
import deepseekHarness from '../assets/harness/deepseek-harness.png'
import mcp from '../assets/harness/mcp.png'
const props = withDefaults(defineProps<{ name: string; size?: number }>(), { size: 32 })
interface Logo { src: string; background: string; padding: string }
const logos: Record<string, Logo> = {
  'claude-code': { src: claudeCode, background: '#f4e7dc', padding: '17%' },
  'claude-desktop': { src: claudeDesktop, background: '#d97757', padding: '0' },
  cursor: { src: cursor, background: '#000000', padding: '0' },
  codex: { src: codex, background: '#ffffff', padding: '0' },
  vscode: { src: vscode, background: '#ffffff', padding: '12%' },
  'deepseek-harness': { src: deepseekHarness, background: '#ffffff', padding: '0' },
  other: { src: mcp, background: '#000000', padding: '0' },
}
const icon = computed(() => logos[props.name] || logos.other)
</script>
<style scoped>
.harness-icon { display: inline-grid; flex: none; place-items: center; box-sizing: border-box; overflow: hidden; border-radius: 28%; box-shadow: 0 8px 18px -10px rgba(0, 0, 0, .85); }
.harness-icon img { display: block; box-sizing: border-box; width: 100%; height: 100%; object-fit: contain; }
</style>
