<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="topbar-auth">
    <template v-if="auth.session?.authenticated">
      <RouterLink class="auth-default" to="/settings">Default: {{ auth.session.defaultProject || 'All projects' }}</RouterLink>
      <RouterLink class="auth-user" to="/settings"><span class="auth-dot"></span>{{ auth.session.userName }}</RouterLink>
    </template>
  </div>
</template>
<script setup lang="ts">
import { auth } from '../api/auth'
</script>
