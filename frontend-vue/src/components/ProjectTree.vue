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
  <div class="project-tree editor-project-tree editor-tree-project-node">
    <div class="editor-tree-project-row">
      <button class="editor-tree-toggle" type="button" :aria-expanded="!actionsCollapsed" @click="actionsCollapsed = !actionsCollapsed"><svg class="editor-tree-chevron" viewBox="0 0 16 16"><path d="M3.5 5.8 8 10.3l4.5-4.5" /></svg></button>
      <RouterLink class="project-tree-item project-tree-project is-current" :to="{ path: '/project', query: { projectId: project, branchId: branchId } }" :title="projectDisplay"><AppIcon name="folder" :size="17" tree /><span class="editor-tree-project-name">{{ projectDisplay }}</span></RouterLink>
      <div class="editor-tree-bulk-actions">
        <button class="editor-tree-bulk" type="button" title="Collapse all" aria-label="Collapse all" @click.stop="collapseAll"><AppIcon name="chevrons-up" :size="12" /></button>
        <button class="editor-tree-bulk" type="button" title="Expand all" aria-label="Expand all" @click.stop="expandAll"><AppIcon name="chevrons-down" :size="12" /></button>
      </div>
    </div>
    <div class="editor-tree-children" :class="{ collapsed: actionsCollapsed }"><div class="editor-tree-children-inner"><div class="editor-tree-actions">
      <RouterLink class="project-tree-item editor-tree-action" :to="{ path: '/project-settings', query: { projectId: project, branchId: branchId } }"><span class="editor-tree-action-mark">↳</span>Settings</RouterLink>
      <RouterLink class="project-tree-item editor-tree-action" :to="{ path: '/project-cicd', query: { projectId: project, branchId: branchId } }"><span class="editor-tree-action-mark">↳</span>CI/CD</RouterLink>
    </div></div></div>
    <div v-if="loading" class="editor-tree-loading">Loading project files…</div>
    <div v-else-if="error" class="editor-tree-empty">{{ error }}</div>
    <div v-else class="editor-tree-children"><div class="editor-tree-children-inner">
      <TreeFolder v-for="dir in tree.dirs" :key="dir.path" :node="dir" :depth="0" :current="current" :collapsed="allCollapsed" :revision="treeRevision" @menu="openMenu" />
    </div></div>
  </div>
  <Teleport to="body">
    <div v-if="menu" class="editor-tree-menu" :style="{ left: menu.x + 'px', top: menu.y + 'px' }" @click.stop>
      <div class="editor-tree-menu-head">{{ menu.node.name }}</div>
      <button v-if="menu.node.canAdd" type="button" @click="createFolder(menu.node)">Create folder</button>
      <button v-if="menu.node.canDelete" class="is-danger" type="button" @click="removeFolder(menu.node)">Delete folder</button>
      <div v-if="!menu.node.canAdd && !menu.node.canDelete" class="editor-tree-menu-note">Protected folder</div>
    </div>
  </Teleport>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from './AppIcon.vue'
import TreeFolder from './TreeFolder.vue'
import { addFile, ensureDir, makeNode, markResourceRoot, sortTree, type TreeNode } from './projectTree'
import { api } from '../api/client'
import { projectRelativePath } from '../api/display'
import type { EcosystemSummary, Feature, Plan, ResourceEntry } from '../api/types'
import { useProjectBranch } from '../composables/useProjectBranch'

const props = defineProps<{ project: string; projectLabel?: string }>()
const projectDisplay = computed(() => props.projectLabel || props.project)
const { branchId } = useProjectBranch(computed(() => props.project))
const route = useRoute()
const tree = ref<TreeNode>(makeNode('', props.project))
const loading = ref(true)
const error = ref('')
const actionsCollapsed = ref(true)
const allCollapsed = ref(true)
const treeRevision = ref(0)
const activeRoot = () => props.project
function projectRelativeId(value: string) {
  const prefix = `/${activeRoot()}/`
  return value.startsWith(prefix) ? value.slice(prefix.length) : value.replace(/^\/+/, '')
}
function ecosystemIdFor(name: string) { return `/${activeRoot()}/ecosystems/${name}/${name}.json` }
function visible(path: string) {
  const prefix = `/${activeRoot()}/`
  if (!path.startsWith(prefix)) return false
  const relative = path.slice(prefix.length)
  return !relative.split('/').some((part) => part.startsWith('.'))
}
const current = ref('')
const menu = ref<{ x: number; y: number; node: TreeNode } | null>(null)

function refreshCurrent() {
  current.value = currentPath()
  const mark = (node: TreeNode) => {
    node.files.forEach((file) => { file.current = file.path === current.value })
    node.dirs.forEach(mark)
  }
  mark(tree.value)
}

function currentPath() {
  if (route.name === 'feature-edit') return projectRelativeId(String(route.query.featureId || ''))
  if (route.name === 'plan-edit') return projectRelativeId(String(route.query.planId || ''))
  if (route.name === 'ecosystem-edit') return `ecosystems/${String(route.query.ecosystem || '')}/${String(route.query.ecosystem || '')}.json`
  if (route.name === 'resource-edit') {
    const scope = String(route.query.scope || 'test')
    return scope === 'ecosystem'
      ? `ecosystems/${String(route.query.ecosystem || '')}/resources/${String(route.query.path || '')}`
      : `tests/resources/${String(route.query.path || '')}`
  }
  return ''
}

function featureHref(featureId: string) { return { path: '/feature-edit', query: { featureId: featureId, projectId: props.project, branchId: branchId.value } } }
function planHref(planId: string) { return { path: '/plan-edit', query: { planId: planId, projectId: props.project, branchId: branchId.value } } }
function ecosystemHref(name: string) { return { path: '/ecosystem-edit', query: { ecosystem: name, workspace: props.project, projectId: props.project, branchId: branchId.value } } }
function resourceHref(scope: 'test' | 'ecosystem', path: string, ecosystem = '') {
  return { path: '/resource-edit', query: { projectId: props.project, branchId: branchId.value, scope, path, ...(ecosystem ? { ecosystem } : {}) } }
}

async function load() {
  loading.value = true; error.value = ''
  current.value = currentPath()
  if (!branchId.value) return
  try {
    const [features, plans, ecosystems, resources] = await Promise.all([
      api<Feature[]>(`/tests-api/api/feature/catalog?branchId=${encodeURIComponent(branchId.value)}`).catch(() => []),
      api<Plan[]>(`/tests-api/api/feature/plan/plans?branchId=${encodeURIComponent(branchId.value)}`).catch(() => []),
      api<EcosystemSummary[]>(`/launcher-api/api/ecosystems?branchId=${encodeURIComponent(branchId.value)}`).catch(() => []),
      api<ResourceEntry[]>(`/tests-api/api/resources?projectId=${encodeURIComponent(activeRoot())}&branchId=${encodeURIComponent(branchId.value)}`).catch(() => []),
    ])
    const root = makeNode('', activeRoot())
    ;['ecosystems', 'tests', 'tests/features', 'tests/plans', 'tests/resources'].forEach((path) => ensureDir(root, path))
    const ownFeatures = features.filter((item) => visible(String(item.featureId || '')))
    const ownPlans = plans.filter((item) => visible(String(item.planId || '')))
    const ownEcosystems = ecosystems.filter((item) => item.ecosystemId === `/${activeRoot()}/ecosystems/${item.name}/${item.name}.json`)
    ownFeatures.forEach((item) => addFile(root, { path: projectRelativeId(item.featureId), name: item.featureId.split('/').pop() || '', href: featureHref(item.featureId), icon: 'feature', title: projectRelativePath(item.featureId, props.project), current: false }))
    ownPlans.forEach((item) => { const plan = item.planId || ''; addFile(root, { path: projectRelativeId(plan), name: plan.split('/').pop() || '', href: planHref(plan), icon: 'plan', title: projectRelativePath(plan, props.project), current: false }) })
    ownEcosystems.forEach((item) => addFile(root, { path: `ecosystems/${item.name}/${item.name}.json`, name: `${item.name}.json`, href: ecosystemHref(item.name), icon: 'ecosystem', title: `ecosystems/${item.name}/${item.name}.json`, current: false }))
    resources.filter((item) => !item.path.split('/').some((part) => part.startsWith('.'))).forEach((item) => addFile(root, { path: `tests/resources/${item.path}`, name: item.path.split('/').pop() || '', href: resourceHref('test', item.path), icon: 'file', title: `tests/resources/${item.path}`, size: item.size, current: false }))
    ownEcosystems.forEach((item) => ensureDir(root, `ecosystems/${item.name}/resources`))
    for (const eco of ownEcosystems) {
      const entries = await api<ResourceEntry[]>(`/launcher-api/api/ecosystems/resources?ecosystemId=${encodeURIComponent(eco.ecosystemId)}&branchId=${encodeURIComponent(branchId.value)}`).catch(() => [])
      entries.filter((entry) => !entry.path.split('/').some((part) => part.startsWith('.'))).forEach((entry) => addFile(root, { path: `ecosystems/${eco.name}/resources/${entry.path}`, name: entry.path.split('/').pop() || '', href: resourceHref('ecosystem', entry.path, eco.name), icon: 'file', title: `ecosystems/${eco.name}/resources/${entry.path}`, size: entry.size, current: false }))
    }
    markResourceRoot(root, 'tests/resources', 'test')
    ownEcosystems.forEach((item) => markResourceRoot(root, `ecosystems/${item.name}/resources`, 'ecosystem', item.name))
    const markCurrent = (node: TreeNode) => { node.files.forEach((file) => { file.current = file.path === current.value }); node.dirs.forEach(markCurrent) }
    markCurrent(root)
    sortTree(root)
    tree.value = root
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { loading.value = false }
}

function openMenu(payload: { event: MouseEvent; node: TreeNode }) {
  const zoom = Number.parseFloat(getComputedStyle(document.body).zoom) || 1
  menu.value = { x: payload.event.clientX / zoom, y: payload.event.clientY / zoom, node: payload.node }
}

async function createFolder(node: TreeNode) {
  const name = window.prompt(`New folder in ${node.resourcePath || 'resources'}:`, '')
  menu.value = null
  if (name == null) return
  const trimmed = name.trim()
  if (!trimmed || !/^[A-Za-z0-9._-]+$/.test(trimmed)) { window.alert('Use letters, digits, dots, underscores or hyphens.'); return }
  const path = node.resourcePath ? `${node.resourcePath}/${trimmed}` : trimmed
  try {
    if (node.resourceScope === 'ecosystem') await api('/launcher-api/api/ecosystems/resources/folder', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ path, ecosystemId: ecosystemIdFor(node.resourceEcosystem || '') }) })
    else await api(`/tests-api/api/resources/folder?branchId=${encodeURIComponent(branchId.value)}`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ projectId: activeRoot(), path }) })
    await load()
  } catch (e) { window.alert(`Could not create folder: ${e instanceof Error ? e.message : e}`) }
}

async function removeFolder(node: TreeNode) {
  menu.value = null
  if (!window.confirm(`Remove folder “${node.resourcePath}” and all files inside it?`)) return
  try {
    if (node.resourceScope === 'ecosystem') await api(`/launcher-api/api/ecosystems/resources/folder?ecosystemId=${encodeURIComponent(ecosystemIdFor(node.resourceEcosystem || ''))}&path=${encodeURIComponent(node.resourcePath || '')}&branchId=${encodeURIComponent(branchId.value)}`, { method: 'DELETE' })
    else await api(`/tests-api/api/resources/folder?projectId=${encodeURIComponent(activeRoot())}&path=${encodeURIComponent(node.resourcePath || '')}&branchId=${encodeURIComponent(branchId.value)}`, { method: 'DELETE' })
    await load()
  } catch (e) { window.alert(`Could not remove folder: ${e instanceof Error ? e.message : e}`) }
}

function collapseAll() {
  allCollapsed.value = true
  actionsCollapsed.value = true
  treeRevision.value += 1
}

function expandAll() {
  allCollapsed.value = false
  actionsCollapsed.value = false
  treeRevision.value += 1
}

function closeMenu(event: MouseEvent) { if (menu.value && !(event.target as Element)?.closest?.('.editor-tree-menu')) menu.value = null }
onMounted(() => { load(); document.addEventListener('pointerdown', closeMenu) })
onBeforeUnmount(() => document.removeEventListener('pointerdown', closeMenu))
watch(() => [props.project, branchId.value], load)
watch(() => route.fullPath, refreshCurrent)
</script>
