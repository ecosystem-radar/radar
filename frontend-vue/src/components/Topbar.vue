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
  <header class="topbar" :class="{ 'library-topbar': library }">
    <template v-if="library">
      <div class="library-topbar-left">
        <RouterLink class="library-topbar-brand" to="/radar-hub">
          <img src="/radar-icon.svg" alt="">
          <strong>Radar Hub</strong>
        </RouterLink>
        <nav class="library-topbar-nav" aria-label="Workspace">
          <RouterLink to="/projects">Projects</RouterLink>
          <RouterLink to="/settings">Settings</RouterLink>
        </nav>
      </div>
      <AuthBadge />
    </template>
    <template v-else>
    <div class="crumbs"><span>Workspace</span><template v-if="showProjects"><span class="crumb-sep">/</span><RouterLink to="/projects">Projects</RouterLink></template><template v-if="project"><span class="crumb-sep">/</span><RouterLink :to="{ path: '/project', query: { projectId: project, branchId: String(route.query.branchId || ''), showProject: '1' } }">{{ projectLabel }}</RouterLink></template><template v-for="(crumb, index) in tail" :key="crumb + index"><span class="crumb-sep">/</span><strong v-if="index === tail.length - 1">{{ crumb }}</strong><span v-else>{{ crumb }}</span></template></div>
    <div class="topbar-actions"><RouterLink v-if="back && route.name !== 'projects'" class="btn btn-ghost" :to="back"><AppIcon name="arrow" :size="12" /><span>Back</span></RouterLink><AuthBadge /></div>
    </template>
  </header>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from './AppIcon.vue'
import AuthBadge from './AuthBadge.vue'
import { getProjects } from '../api/catalog'
import { projectIdFromQuery } from '../api/display'
import type { Project } from '../api/types'
const route = useRoute()
const project = computed(() => projectIdFromQuery(route.query))
const projects = ref<Project[]>([])
const projectLabel = computed(() => projects.value.find((item) => item.id === project.value)?.name || project.value)
onMounted(async () => { try { projects.value = await getProjects() } catch { /* keep id */ } })
const crumbs = computed(() => (route.meta.crumbs as string[] | undefined) || [])
const showProjects = computed(() => Boolean(project.value) || crumbs.value.includes('Projects'))
const tail = computed(() => route.name === 'projects' ? [] : crumbs.value.filter((crumb) => crumb !== 'Projects'))
const back = computed(() => project.value ? { path: '/project', query: { projectId: project.value, branchId: String(route.query.branchId || ''), showProject: '1' } } : { path: '/projects' })
const library = computed(() => Boolean(route.meta.library))
</script>
