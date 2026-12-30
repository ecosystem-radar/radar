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
  <div class="app-shell">
    <Sidebar v-if="!library" />
    <main class="main" :class="{ 'main--library': library }"><Topbar /><slot /></main>
    <PlanRunMenu v-if="panelVisible" :project="planPanel.project" :only-plan="planPanel.onlyPlan" :only-plan-name="planPanel.onlyPlanName" :include-temporary="planPanel.includeTemporary" :open="planPanel.open" :reveal="planPanel.reveal" :focus-plan="planPanel.focusPlan" :context="planPanel.context" @update:open="planPanel.open = $event" />
  </div>
</template>
<script setup lang="ts">
import Sidebar from './Sidebar.vue'
import Topbar from './Topbar.vue'
import PlanRunMenu from './PlanRunMenu.vue'
import { computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { projectIdFromQuery } from '../api/display'
import { planPanel } from '../ui/planPanel'
import { useLayoutSettings } from '../composables/useLayoutSettings'

const route = useRoute()
const { layout, load: loadLayout } = useLayoutSettings()
const currentProject = computed(() => route.meta.projectTree ? projectIdFromQuery(route.query) : '')
const panelVisible = computed(() => planPanel.visible && route.name !== 'project' && Boolean(currentProject.value) && planPanel.project === currentProject.value)
const library = computed(() => Boolean(route.meta.library))

onMounted(async () => {
  await loadLayout()
  planPanel.open = layout.value.planPanelOpen
})
</script>
