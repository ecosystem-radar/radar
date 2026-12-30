<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="hub-code-view" :class="{ compact }">
    <CodeEditor :model-value="content" :path="path" readonly />
  </div>
</template>
<script setup lang="ts">
import CodeEditor from './CodeEditor.vue'
withDefaults(defineProps<{ content: string; path: string; compact?: boolean }>(), { compact: false })
</script>
