<template>
  <AuthGate>
    <RouterView v-slot="{ Component, route }">
      <AppShell v-if="!route.meta.bare"><component :is="Component" /></AppShell>
      <component :is="Component" v-else />
    </RouterView>
  </AuthGate>
</template>
<script setup lang="ts">
import AppShell from './components/AppShell.vue'
import AuthGate from './components/AuthGate.vue'
</script>
