<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <span v-if="open" class="save-branch-hint" role="status">
    <span>{{ message || 'The main branch is read-only. Create a new branch to edit.' }}</span>
    <button class="save-branch-hint-ok" type="button" @click.stop="$emit('close')">ok</button>
  </span>
</template>
<script setup lang="ts">
defineProps<{ open: boolean; message?: string }>()
defineEmits<{ close: [] }>()
</script>
