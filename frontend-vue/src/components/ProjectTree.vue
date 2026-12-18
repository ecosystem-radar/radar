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
      <RouterLink class="project-tree-item project-tree-project is-current" :to="{ path: '/project', query: { projectId: project, branchId: branchId, showProject: '1' } }" :title="projectDisplay"><AppIcon name="folder" :size="17" tree /><span class="editor-tree-project-name">{{ projectDisplay }}</span></RouterLink>
      <div class="editor-tree-bulk-actions">
        <button class="editor-tree-bulk" type="button" title="Collapse all" aria-label="Collapse all" @click.stop="collapseAll"><AppIcon name="chevrons-up" :size="12" /></button>
        <button class="editor-tree-bulk" type="button" title="Expand all" aria-label="Expand all" @click.stop="expandAll"><AppIcon name="chevrons-down" :size="12" /></button>
      </div>
    </div>
    <div class="editor-tree-children"><div class="editor-tree-children-inner"><div class="editor-tree-actions">
      <RouterLink class="project-tree-item editor-tree-action" :to="{ path: '/project-settings', query: { projectId: project, branchId: branchId } }"><span class="editor-tree-action-mark">↳</span>Settings</RouterLink>
      <RouterLink class="project-tree-item editor-tree-action" :to="{ path: '/project-cicd', query: { projectId: project, branchId: branchId } }"><span class="editor-tree-action-mark">↳</span>CI/CD</RouterLink>
    </div></div></div>
    <div v-if="loading" class="editor-tree-loading">Loading project files…</div>
    <div v-else-if="error" class="editor-tree-empty">{{ error }}</div>
    <div v-else class="editor-tree-children"><div class="editor-tree-children-inner">
      <TreeFolder v-for="dir in tree.dirs" :key="dir.path" :node="dir" :depth="0" :current="current" :expanded-paths="expandedFolders" @menu="openMenu" @toggle="toggleFolder" />
    </div></div>
  </div>
  <Teleport to="body">
    <div v-if="menu" class="editor-tree-menu" :style="{ left: menu.x + 'px', top: menu.y + 'px' }" @click.stop>
      <div class="editor-tree-menu-head">{{ menu.node.name }}</div>
      <button v-if="menu.node.canAdd" type="button" @click="createFolder(menu.node)">Create folder</button>
      <button v-if="menu.node.canDelete" class="is-danger" type="button" @click="removeFolder(menu.node)">Delete folder</button>
      <div v-if="menu.node.required && !menu.node.canAdd && !menu.node.canDelete" class="editor-tree-menu-note">Protected folder</div>
    </div>
  </Teleport>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from './AppIcon.vue'
import TreeFolder from './TreeFolder.vue'
import { addFile, ensureDir, makeNode, markResourceRoot, sortTree, type TreeNode } from './projectTree'
import { api } from '../api/client'
import { createProjectResourceFolder, deleteProjectResourceFolder, getProjectResources, getUserSettings, saveUserSettings } from '../api/catalog'
import { projectRelativePath } from '../api/display'
import type { EcosystemSummary, Feature, Plan, ProjectResource, FoldingSettings, SelectedFileSettings, UserSettings } from '../api/types'
import { useProjectBranch } from '../composables/useProjectBranch'

const props = defineProps<{ project: string; projectLabel?: string }>()
const projectDisplay = computed(() => props.projectLabel || props.project)
const { branchId } = useProjectBranch(computed(() => props.project))
const route = useRoute()
const router = useRouter()
const tree = ref<TreeNode>(makeNode('', props.project))
const loading = ref(true)
const error = ref('')
const expandedFolders = ref<string[]>([])
const foldingSettings = ref<FoldingSettings>({ projectTree: {} })
const selectedFiles = ref<SelectedFileSettings>({ projectFiles: {} })
const settingsLoaded = ref(false)
let settingsSaveInFlight = false
let settingsSaveQueued = false
const activeRoot = () => props.project
function projectRelativeId(value: string) {
  const prefix = `/${activeRoot()}/`
  return value.startsWith(prefix) ? value.slice(prefix.length) : value.replace(/^\/+/, '')
}
function visible(path: string) {
  const prefix = `/${activeRoot()}/`
  if (!path.startsWith(prefix)) return false
  const relative = path.slice(prefix.length)
  return !relative.split('/').some((part) => part.startsWith('.'))
}
const current = ref('')
const menu = ref<{ x: number; y: number; node: TreeNode } | null>(null)

function editorPath() {
  if (route.name === 'feature-edit') return projectRelativeId(String(route.query.featureId || ''))
  if (route.name === 'plan-edit') return projectRelativeId(String(route.query.planId || ''))
  if (route.name === 'ecosystem-edit') return projectRelativeId(String(route.query.ecosystemId || ''))
  if (route.name === 'resource-edit') {
    if (route.query.resourceId) return projectRelativeId(String(route.query.resourceId))
    const scope = String(route.query.scope || 'test')
    return scope === 'ecosystem'
      ? `ecosystems/resources/${String(route.query.path || '')}`
      : `tests/resources/${String(route.query.path || '')}`
  }
  return ''
}

function selectedFileFor(projectId: string, branch: string) {
  return selectedFiles.value.projectFiles?.[projectId]?.[branch] || ''
}

function currentPath() {
  const editor = editorPath()
  if (editor) return editor
  return selectedFileFor(props.project, branchId.value)
}

function treeFile(node: TreeNode, path: string): TreeNode['files'][number] | undefined {
  const own = node.files.find((file) => file.path === path)
  if (own) return own
  for (const dir of node.dirs) {
    const found = treeFile(dir, path)
    if (found) return found
  }
  return undefined
}

function openRememberedFile() {
  if (!settingsLoaded.value || route.name !== 'project' || route.query.showProject === '1') return
  const file = treeFile(tree.value, current.value)
  if (file) void router.replace(file.href)
}

function rememberSelectedFile(path: string) {
  if (!settingsLoaded.value || !path || !props.project || !branchId.value) return
  if (selectedFileFor(props.project, branchId.value) === path) return
  const copy = JSON.parse(JSON.stringify(selectedFiles.value || {})) as SelectedFileSettings
  const projectFiles = { ...(copy.projectFiles || {}) }
  const project = { ...(projectFiles[props.project] || {}) }
  project[branchId.value] = path
  projectFiles[props.project] = project
  copy.projectFiles = projectFiles
  selectedFiles.value = copy
  void persistSettings()
}

function expandParents(path: string) {
  const parts = path.split('/').filter(Boolean)
  const next = [...expandedFolders.value]
  for (let i = 1; i < parts.length; i += 1) {
    const folder = parts.slice(0, i).join('/')
    if (!next.includes(folder)) next.push(folder)
  }
  if (next.length !== expandedFolders.value.length) {
    expandedFolders.value = next
    void persistTreeState()
  }
}

function revealCurrentFile() {
  void nextTick(() => {
    window.setTimeout(() => {
      document.querySelector('.editor-tree-file.is-current')?.scrollIntoView({ block: 'nearest' })
    }, 0)
  })
}

function refreshCurrent() {
  const editor = editorPath()
  current.value = editor || selectedFileFor(props.project, branchId.value)
  if (editor) rememberSelectedFile(editor)
  if (current.value) expandParents(current.value)
  const mark = (node: TreeNode) => {
    node.files.forEach((file) => { file.current = file.path === current.value })
    node.dirs.forEach(mark)
  }
  mark(tree.value)
  revealCurrentFile()
  openRememberedFile()
}

function featureHref(featureId: string) { return { path: '/feature-edit', query: { featureId: featureId, projectId: props.project, branchId: branchId.value } } }
function planHref(planId: string) { return { path: '/plan-edit', query: { planId: planId, projectId: props.project, branchId: branchId.value } } }
function ecosystemHref(ecosystemId: string) { return { path: '/ecosystem-edit', query: { ecosystemId, workspace: props.project, projectId: props.project, branchId: branchId.value } } }
function resourceId(scope: 'test' | 'ecosystem', path: string) {
  const root = `/${activeRoot()}/${scope === 'ecosystem' ? 'ecosystems' : 'tests'}/resources`
  return path ? `${root}/${path}` : root
}
function resourceHref(scope: 'test' | 'ecosystem', path: string) {
  return { path: '/resource-edit', query: { resourceId: resourceId(scope, path), projectId: props.project, branchId: branchId.value } }
}

function allFolderPaths(node: TreeNode, paths: string[] = []) {
  node.dirs.forEach((dir) => {
    paths.push(dir.path)
    allFolderPaths(dir, paths)
  })
  return paths
}

function expandedFor(projectId: string, branch: string) {
  const entry = foldingSettings.value.projectTree?.[projectId]?.[branch]
  return Array.isArray(entry?.expanded) ? entry.expanded.filter((path): path is string => typeof path === 'string') : []
}

async function persistTreeState() {
  const projectId = props.project
  const branch = branchId.value
  if (!projectId || !branch) return
  const copy = JSON.parse(JSON.stringify(foldingSettings.value || {})) as FoldingSettings
  const projectTree = { ...(copy.projectTree || {}) }
  const project = { ...(projectTree[projectId] || {}) }
  const branchSettings = { ...(project[branch] || {}) }
  if (expandedFolders.value.length) branchSettings.expanded = [...expandedFolders.value]
  else delete branchSettings.expanded
  if (Object.keys(branchSettings).length) project[branch] = branchSettings
  else delete project[branch]
  if (Object.keys(project).length) projectTree[projectId] = project
  else delete projectTree[projectId]
  if (Object.keys(projectTree).length) copy.projectTree = projectTree
  else delete copy.projectTree
  foldingSettings.value = copy
  await persistSettings()
}

async function persistSettings() {
  if (!settingsLoaded.value) return
  if (settingsSaveInFlight) {
    settingsSaveQueued = true
    return
  }
  settingsSaveInFlight = true
  try {
    do {
      settingsSaveQueued = false
      const snapshot: UserSettings = {
        foldingSettings: JSON.parse(JSON.stringify(foldingSettings.value)) as FoldingSettings,
        selectedFiles: JSON.parse(JSON.stringify(selectedFiles.value)) as SelectedFileSettings,
      }
      try { await saveUserSettings(snapshot) } catch { /* keep the current local state */ }
    } while (settingsSaveQueued)
  } finally {
    settingsSaveInFlight = false
  }
}

function toggleFolder(path: string) {
  expandedFolders.value = expandedFolders.value.includes(path)
    ? expandedFolders.value.filter((item) => item !== path)
    : [...expandedFolders.value, path]
  void persistTreeState()
}

async function load() {
  loading.value = true; error.value = ''
  settingsLoaded.value = false
  current.value = currentPath()
  if (!branchId.value) {
    expandedFolders.value = []
    selectedFiles.value = { projectFiles: {} }
    return
  }
  try {
    const [features, plans, ecosystems, resources, userSettings] = await Promise.all([
      api<Feature[]>(`/tests-api/api/feature/catalog?branchId=${encodeURIComponent(branchId.value)}`).catch(() => []),
      api<Plan[]>(`/tests-api/api/feature/plan/plans?branchId=${encodeURIComponent(branchId.value)}`).catch(() => []),
      api<EcosystemSummary[]>(`/launcher-api/api/ecosystems?branchId=${encodeURIComponent(branchId.value)}`).catch(() => []),
      getProjectResources(resourceId('test', ''), branchId.value).catch(() => []),
      getUserSettings().catch(() => null),
    ])
    foldingSettings.value = userSettings?.foldingSettings || { projectTree: {} }
    selectedFiles.value = userSettings?.selectedFiles || { projectFiles: {} }
    settingsLoaded.value = Boolean(userSettings)
    expandedFolders.value = expandedFor(props.project, branchId.value)
    const root = makeNode('', activeRoot())
    ;['ecosystems', 'ecosystems/definitions', 'ecosystems/resources', 'tests', 'tests/features', 'tests/plans', 'tests/resources'].forEach((path) => ensureDir(root, path))
    ;['ecosystems', 'ecosystems/definitions', 'ecosystems/resources', 'tests', 'tests/features', 'tests/plans', 'tests/resources'].forEach((path) => { ensureDir(root, path).required = true })
    const ownFeatures = features.filter((item) => visible(String(item.featureId || '')))
    const ownPlans = plans.filter((item) => visible(String(item.planId || '')))
    const ownEcosystems = ecosystems.filter((item) => item.ecosystemId.startsWith(`/${activeRoot()}/ecosystems/definitions/`))
    ownFeatures.forEach((item) => addFile(root, { path: projectRelativeId(item.featureId), name: item.featureId.split('/').pop() || '', href: featureHref(item.featureId), icon: 'feature', title: projectRelativePath(item.featureId, props.project), current: false }))
    ownPlans.forEach((item) => { const plan = item.planId || ''; addFile(root, { path: projectRelativeId(plan), name: plan.split('/').pop() || '', href: planHref(plan), icon: 'plan', title: projectRelativePath(plan, props.project), current: false }) })
    ownEcosystems.forEach((item) => { const path = projectRelativeId(item.ecosystemId); addFile(root, { path, name: item.ecosystemId.split('/').pop() || '', href: ecosystemHref(item.ecosystemId), icon: 'ecosystem', title: path, current: false }) })
    resources.filter((item) => !item.path.split('/').some((part) => part.startsWith('.'))).forEach((item) => addFile(root, { path: `tests/resources/${item.path}`, name: item.path.split('/').pop() || '', href: resourceHref('test', item.path), icon: 'file', title: `tests/resources/${item.path}`, size: item.size, current: false }))
    const ecosystemResources = await getProjectResources(resourceId('ecosystem', ''), branchId.value).catch(() => [])
    ecosystemResources.filter((entry) => !entry.path.split('/').some((part) => part.startsWith('.'))).forEach((entry) => addFile(root, { path: `ecosystems/resources/${entry.path}`, name: entry.path.split('/').pop() || '', href: resourceHref('ecosystem', entry.path), icon: 'file', title: `ecosystems/resources/${entry.path}`, size: entry.size, current: false }))
    markResourceRoot(root, 'tests/resources', 'test')
    markResourceRoot(root, 'ecosystems/resources', 'ecosystem')
    const markCurrent = (node: TreeNode) => { node.files.forEach((file) => { file.current = file.path === current.value }); node.dirs.forEach(markCurrent) }
    markCurrent(root)
    sortTree(root)
    tree.value = root
    refreshCurrent()
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { loading.value = false }
}

function openMenu(payload: { event: MouseEvent; node: TreeNode }) {
  if (!payload.node.canAdd && !payload.node.canDelete && !payload.node.required) return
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
    const folderId = resourceId(node.resourceScope || 'test', path)
    await createProjectResourceFolder(folderId, branchId.value)
    await load()
  } catch (e) { window.alert(`Could not create folder: ${e instanceof Error ? e.message : e}`) }
}

async function removeFolder(node: TreeNode) {
  menu.value = null
  if (!window.confirm(`Remove folder “${node.resourcePath}” and all files inside it?`)) return
  try {
    const folderId = resourceId(node.resourceScope || 'test', node.resourcePath || '')
    await deleteProjectResourceFolder(folderId, branchId.value)
    await load()
  } catch (e) { window.alert(`Could not remove folder: ${e instanceof Error ? e.message : e}`) }
}

function collapseAll() {
  expandedFolders.value = []
  void persistTreeState()
}

function expandAll() {
  expandedFolders.value = allFolderPaths(tree.value)
  void persistTreeState()
}

function closeMenu(event: MouseEvent) { if (menu.value && !(event.target as Element)?.closest?.('.editor-tree-menu')) menu.value = null }
onMounted(() => { load(); document.addEventListener('pointerdown', closeMenu) })
onBeforeUnmount(() => document.removeEventListener('pointerdown', closeMenu))
watch(() => [props.project, branchId.value], load)
watch(() => route.fullPath, refreshCurrent)
</script>
