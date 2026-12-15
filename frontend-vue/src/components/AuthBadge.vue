<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="topbar-auth">
    <template v-if="auth.session?.authenticated">
      <RouterLink class="auth-default" to="/settings">Default: {{ defaultProjectLabel }}</RouterLink>
      <RouterLink class="auth-user" to="/settings"><span class="auth-dot"></span>{{ auth.session.userName }}</RouterLink>
    </template>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { auth } from '../api/auth'
import { getProjects } from '../api/catalog'
import type { Project } from '../api/types'
const projects = ref<Project[]>([])
const defaultProjectLabel = computed(() => {
  if (!auth.session?.defaultProject) return 'All projects'
  return projects.value.find((item) => (item.projectId || item.id) === auth.session?.defaultProject)?.name || 'Default project'
})
onMounted(async () => { try { projects.value = await getProjects() } catch { /* keep label */ } })
</script>
