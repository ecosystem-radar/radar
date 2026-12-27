<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <aside class="sidebar">
    <RouterLink class="brand" to="/projects" aria-label="Radar projects"><img class="brand-mark" src="/radar-icon.svg" alt=""><span class="brand-copy"><strong>Radar</strong><small>control room</small></span></RouterLink>
    <ProjectTree v-if="projectTree" :project="project" :project-label="projectName" />
    <nav v-else class="nav">
      <template v-for="item in navigation" :key="item.label">
        <div v-if="item.children" class="nav-group" :class="{ 'is-open': openGroups[item.label] }">
          <button class="nav-item nav-group-trigger" :class="{ active: groupActive(item) }" type="button" :aria-expanded="Boolean(openGroups[item.label])" @click="toggleGroup(item.label)">
            <AppIcon :name="item.icon" />
            <span>{{ item.label }}</span>
            <AppIcon name="chevron" :size="11" class="nav-group-chevron" />
          </button>
          <div v-if="openGroups[item.label]" class="nav-submenu">
            <RouterLink v-for="child in item.children" :key="child.to" class="nav-item nav-subitem" :class="{ active: isActive(child.to) }" :to="child.to">
              <AppIcon :name="child.icon" />
              <span>{{ child.label }}</span>
            </RouterLink>
          </div>
        </div>
        <a v-else-if="item.external" class="nav-item" :class="{ 'is-empty': !item.to }" :href="item.to || undefined" :target="item.to ? '_blank' : undefined" :rel="item.to ? 'noopener' : undefined" :aria-disabled="item.to ? undefined : 'true'" @click="!item.to && $event.preventDefault()"><AppIcon :name="item.icon" /><span>{{ item.label }}</span></a>
        <RouterLink v-else class="nav-item" :class="{ active: isActive(item.to) }" :to="item.to"><AppIcon :name="item.icon" /><span>{{ item.label }}</span></RouterLink>
      </template>
    </nav>
    <div class="sidebar-resizer" role="separator" tabindex="0" aria-orientation="vertical" aria-label="Resize navigation" @pointerdown="startResize" @dblclick="resetWidth" @keydown="resizeKey"></div>
    <div class="sidebar-foot"><div class="sidebar-signature">RADAR / 2026</div></div>
  </aside>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from './AppIcon.vue'
import ProjectTree from './ProjectTree.vue'
import { getProjects } from '../api/catalog'
import { projectIdFromQuery } from '../api/display'
import { useLayoutSettings } from '../composables/useLayoutSettings'
import type { Project } from '../api/types'
interface NavChild { to: string; label: string; icon: string }
interface NavItem { to: string; label: string; icon: string; external?: boolean; children?: NavChild[] }
const route = useRoute()
const project = computed(() => projectIdFromQuery(route.query))
const projects = ref<Project[]>([])
const openGroups = ref<Record<string, boolean>>({ AI: route.path.startsWith('/ai') })
const projectName = computed(() => projects.value.find((item) => item.id === project.value)?.name || project.value)
const { layout, load: loadLayout, update: updateLayout } = useLayoutSettings()

const MIN_WIDTH = 200
const MAX_WIDTH = 460
const DEFAULT_WIDTH = 236
const getShell = () => document.querySelector('.app-shell') as HTMLElement | null
const currentWidth = () => Number.parseFloat(getComputedStyle(getShell() || document.body).getPropertyValue('--sidebar-w')) || DEFAULT_WIDTH
const scale = () => Number.parseFloat(getComputedStyle(document.body).zoom) || 1
function applyWidth(value: number) {
  const shell = getShell(); if (!shell) return
  shell.style.setProperty('--sidebar-w', `${Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, Math.round(value)))}px`)
}
function persistWidth() { void updateLayout({ sidebarWidth: Math.round(currentWidth()) }) }
function resetWidth() { applyWidth(DEFAULT_WIDTH); persistWidth() }
function startResize(event: PointerEvent) {
  event.preventDefault(); const startX = event.clientX; const startWidth = currentWidth(); const factor = scale();
  document.body.classList.add('is-resizing')
  const move = (next: PointerEvent) => applyWidth(startWidth + (next.clientX - startX) / factor)
  const finish = () => { window.removeEventListener('pointermove', move); window.removeEventListener('pointerup', finish); document.body.classList.remove('is-resizing'); persistWidth() }
  window.addEventListener('pointermove', move); window.addEventListener('pointerup', finish); window.addEventListener('pointercancel', finish)
}
function resizeKey(event: KeyboardEvent) {
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
  event.preventDefault(); applyWidth(currentWidth() + (event.key === 'ArrowRight' ? 10 : -10)); persistWidth()
}
onMounted(async () => { await loadLayout(); applyWidth(layout.value.sidebarWidth); try { projects.value = await getProjects() } catch { /* keep id */ } })
const projectTree = computed(() => Boolean(route.meta.projectTree && project.value))
const navigation: NavItem[] = [
  { to: '/projects', label: 'Projects', icon: 'boxes' },
  { to: '/eco-units', label: 'Units library', icon: 'cube' },
  { to: '/scan-steps', label: 'Steps library', icon: 'test-step' },
  { to: '/runtimes', label: 'Runtimes', icon: 'docker' },
  { to: '', label: 'AI', icon: 'ai', children: [{ to: '/ai/mcp', label: 'MCP Radar', icon: 'mcp' }] },
  { to: '', label: 'F.A.Q.', icon: 'article', external: true },
  { to: '/settings', label: 'Settings', icon: 'settings' },
]
function isActive(to: string) { return route.path === to || route.path.startsWith(`${to}/`) }
function groupActive(item: NavItem) { return Boolean(item.children?.some((child) => isActive(child.to))) }
function toggleGroup(label: string) { openGroups.value[label] = !openGroups.value[label] }
</script>
