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
  <aside class="sidebar">
    <RouterLink class="brand" to="/projects" aria-label="Radar projects"><span class="brand-mark"><span class="brand-ring"></span><span class="brand-core"></span></span><span class="brand-copy"><strong>Radar</strong><small>control room</small></span></RouterLink>
    <ProjectTree v-if="projectTree" :project="project" :draft="draft" />
    <nav v-else class="nav">
      <RouterLink v-for="item in navigation" :key="item.to" class="nav-item" :class="{ active: isActive(item.to) }" :to="item.to"><AppIcon :name="item.icon" /><span>{{ item.label }}</span></RouterLink>
    </nav>
    <div class="sidebar-foot"><div class="sidebar-signature">RADAR / 2026</div></div>
  </aside>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from './AppIcon.vue'
import ProjectTree from './ProjectTree.vue'
const route = useRoute()
const project = computed(() => String(route.query.project || ''))
const draft = computed(() => String(route.query.draft || ''))
const projectTree = computed(() => Boolean(route.meta.projectTree && project.value))
const navigation = [
  { to: '/projects', label: 'Projects', icon: 'boxes' },
  { to: '/ground', label: 'Control panel', icon: 'radar' },
  { to: '/eco-units', label: 'Units library', icon: 'cube' },
  { to: '/scan-steps', label: 'Steps library', icon: 'test-step' },
  { to: '/runtimes', label: 'Runtimes', icon: 'docker' },
  { to: '/chat-console', label: 'AI console', icon: 'chat' },
  { to: '/faq', label: 'F.A.Q.', icon: 'article' },
  { to: '/settings', label: 'Settings', icon: 'settings' },
]
function isActive(to: string) { return route.path === to || route.path.startsWith(`${to}/`) }
</script>
