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
      <RouterLink class="project-tree-item project-tree-project is-current" :to="{ path: '/project', query: { projectId: project, branchId: branchId, showProject: '1' } }" :title="projectDisplay"><AppIcon name="boxes" :size="16" tree /><span class="editor-tree-project-name">{{ projectDisplay }}</span></RouterLink>
      <div class="editor-tree-bulk-actions">
        <button class="editor-tree-bulk" type="button" title="Collapse all" aria-label="Collapse all" @click.stop="collapseAll"><AppIcon name="chevrons-up" :size="12" /></button>
        <button class="editor-tree-bulk" type="button" title="Expand all" aria-label="Expand all" @click.stop="expandAll"><AppIcon name="chevrons-down" :size="12" /></button>
      </div>
    </div>
    <div class="editor-tree-children"><div class="editor-tree-children-inner"><div class="editor-tree-actions">
      <RouterLink class="project-tree-item editor-tree-action" :to="{ path: '/project-settings', query: { projectId: project, branchId: branchId } }"><span class="editor-tree-action-mark">↳</span>Settings</RouterLink>
      <RouterLink class="project-tree-item editor-tree-action" :to="{ path: '/project-cicd', query: { projectId: project, branchId: branchId } }"><span class="editor-tree-action-mark">↳</span>CI/CD</RouterLink>
      <RouterLink class="project-tree-item editor-tree-action" :to="{ path: '/project-pipelines', query: { projectId: project, branchId: branchId } }"><span class="editor-tree-action-mark">↳</span>Pipelines</RouterLink>
    </div></div></div>
    <div v-if="loading" class="editor-tree-loading">Loading project files…</div>
    <div v-else-if="error" class="editor-tree-empty">{{ error }}</div>
    <div v-else class="editor-tree-children"><div class="editor-tree-children-inner">
      <TreeFolder v-for="dir in tree.dirs" :key="dir.path" :node="dir" :depth="0" :current="current" :expanded-paths="expandedFolders" @menu="openMenu" @toggle="toggleFolder" />
      <RouterLink v-for="file in tree.files" :key="file.path" class="project-tree-item editor-tree-file project-tree-root-file" :class="{ 'is-current': file.current }" :data-icon="file.icon" :to="file.href" :title="file.title">
        <AppIcon v-if="file.current" name="chevron" :size="11" class="editor-tree-file-arrow" />
        <AppIcon :name="file.icon" :size="13" tree />
        <span class="editor-tree-file-name">{{ file.name }}</span>
        <span v-if="file.size != null" class="editor-tree-file-meta">{{ formatSize(file.size) }}</span>
      </RouterLink>
    </div></div>
  </div>
  <Teleport to="body">
    <div v-if="menu" class="editor-tree-menu" :style="{ left: menu.x + 'px', top: menu.y + 'px' }" @click.stop>
      <div class="editor-tree-menu-head">{{ menu.node.required ? `${menu.node.name} (protected)` : menu.node.name }}</div>
      <button v-if="menu.node.canAdd" type="button" @click="openAction('create-folder', menu.node)">create folder</button>
      <button v-if="menu.node.content === 'ecosystem'" type="button" @click="openAction('create-ecosystem', menu.node)">create ecosystem</button>
      <button v-if="menu.node.content === 'feature'" type="button" @click="openAction('create-feature', menu.node)">create feature</button>
      <button v-if="menu.node.content === 'plan'" type="button" @click="openAction('create-plan', menu.node)">create plan</button>
      <button v-if="menu.node.content === 'resource'" type="button" @click="openAction('create-file', menu.node)">create file</button>
      <button v-if="menu.node.canDelete" type="button" @click="openAction('rename-folder', menu.node)">rename folder</button>
      <button v-if="menu.node.canDelete" class="is-danger" type="button" @click="openDelete(menu.node)">delete folder</button>
    </div>
  </Teleport>

  <dialog ref="actionDialog" class="create-dialog add-project-dialog">
    <form class="create-dialog-body" @submit.prevent="submitAction">
      <div class="create-dialog-head">
        <div><div class="eyebrow">project tree</div><h2>{{ actionConfig.title }}</h2></div>
        <button class="icon-button" type="button" @click="closeAction"><AppIcon name="x" /></button>
      </div>
      <p v-if="actionNode" class="add-local-copy">in <code>{{ actionNode.path }}</code></p>
      <div class="create-field"><label>{{ actionConfig.label }}</label><input v-model="actionName" :placeholder="actionConfig.placeholder" autofocus autocomplete="off"></div>
      <div v-if="action === 'create-file'" class="create-field"><label>extension</label><input v-model="actionExtension" placeholder="json" autocomplete="off"></div>
      <p v-if="action === 'create-file'" class="add-local-copy">files are always text.</p>
      <div v-if="actionError" class="page-error">{{ actionError }}</div>
      <div class="create-actions">
        <button class="btn btn-ghost" type="button" @click="closeAction">cancel</button>
        <button class="btn btn-primary" type="submit" :disabled="busy">{{ busy ? 'working…' : actionConfig.submit }}</button>
      </div>
    </form>
  </dialog>

  <dialog ref="deleteDialog" class="create-dialog confirm-dialog">
    <div class="create-dialog-body">
      <div class="create-dialog-head">
        <div><div class="eyebrow">project tree</div><h2>delete folder?</h2></div>
        <button class="icon-button" type="button" @click="closeDelete"><AppIcon name="x" /></button>
      </div>
      <p class="confirm-copy">Delete <code>{{ deleteNode?.path }}</code> and everything inside?</p>
      <div v-if="deleteError" class="page-error">{{ deleteError }}</div>
      <div class="create-actions">
        <button class="btn btn-ghost" type="button" @click="closeDelete">cancel</button>
        <button class="btn btn-danger" type="button" :disabled="deleteBusy" @click="deleteFolder">{{ deleteBusy ? 'working…' : 'delete' }}</button>
      </div>
    </div>
  </dialog>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from './AppIcon.vue'
import TreeFolder from './TreeFolder.vue'
import { addFile, ensureDir, makeNode, markContentRoot, sortTree, type TreeNode } from './projectTree'
import { api, formatSize } from '../api/client'
import { createEcosystemSource, createFeatureSource, createPlanSource, createProjectResourceFile, createProjectResourceFolder, deleteProjectResourceFolder, getProjectFolders, getProjectResource, getProjectResources, getUserSettings, renameProjectResourceFolder, saveUserSettings } from '../api/catalog'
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
const PROJECT_PAGE = '__project_page__'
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
type TreeAction = 'create-folder' | 'create-ecosystem' | 'create-feature' | 'create-plan' | 'create-file' | 'rename-folder'
const actionDialog = ref<HTMLDialogElement | null>(null)
const action = ref<TreeAction | null>(null)
const actionNode = ref<TreeNode | null>(null)
const actionName = ref('')
const actionExtension = ref('json')
const actionError = ref('')
const busy = ref(false)
const deleteDialog = ref<HTMLDialogElement | null>(null)
const deleteNode = ref<TreeNode | null>(null)
const deleteError = ref('')
const deleteBusy = ref(false)
const actionConfig = computed(() => {
  switch (action.value) {
    case 'create-folder': return { title: 'create folder', label: 'folder name', placeholder: 'example', submit: 'create' }
    case 'create-ecosystem': return { title: 'create ecosystem', label: 'ecosystem name', placeholder: 'example', submit: 'create' }
    case 'create-feature': return { title: 'create feature', label: 'feature name', placeholder: 'example', submit: 'create' }
    case 'create-plan': return { title: 'create plan', label: 'plan name', placeholder: 'example', submit: 'create' }
    case 'create-file': return { title: 'create file', label: 'file name', placeholder: 'example', submit: 'create' }
    case 'rename-folder': return { title: 'rename folder', label: 'new folder name', placeholder: 'example', submit: 'rename' }
    default: return { title: 'create', label: 'name', placeholder: '', submit: 'create' }
  }
})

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
  return editorPath()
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
  if (!settingsLoaded.value || route.name !== 'project') return
  if (route.query.showProject !== '1') {
    const remembered = selectedFileFor(props.project, branchId.value)
    if (remembered && remembered !== PROJECT_PAGE) {
      const file = treeFile(tree.value, remembered)
      if (file) {
        void router.replace(file.href)
        return
      }
    }
    // Mark the history entry as the project overview so browser Back returns here.
    void router.replace({ path: route.path, query: { ...route.query, showProject: '1' } })
  }
  // The project overview is now the remembered location for this branch.
  rememberLocation(PROJECT_PAGE)
}

function rememberLocation(path: string) {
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
  current.value = editor
  if (editor) rememberLocation(editor)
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
    const [features, plans, ecosystems, resources, readme, userSettings, definitionFolders, featureFolders, planFolders, testResourceFolders, ecosystemResourceFolders] = await Promise.all([
      api<Feature[]>(`/tests-api/api/feature/catalog?branchId=${encodeURIComponent(branchId.value)}`).catch(() => []),
      api<Plan[]>(`/tests-api/api/feature/plan/plans?branchId=${encodeURIComponent(branchId.value)}`).catch(() => []),
      api<EcosystemSummary[]>(`/launcher-api/api/ecosystems?branchId=${encodeURIComponent(branchId.value)}`).catch(() => []),
      getProjectResources(resourceId('test', ''), branchId.value).catch(() => []),
      getProjectResource(`/${props.project}/README.md`, branchId.value).catch(() => null),
      getUserSettings().catch(() => null),
      getProjectFolders(projectFolderId('ecosystems/definitions'), branchId.value).catch(() => []),
      getProjectFolders(projectFolderId('tests/features'), branchId.value).catch(() => []),
      getProjectFolders(projectFolderId('tests/plans'), branchId.value).catch(() => []),
      getProjectFolders(projectFolderId('tests/resources'), branchId.value).catch(() => []),
      getProjectFolders(projectFolderId('ecosystems/resources'), branchId.value).catch(() => []),
    ])
    foldingSettings.value = userSettings?.foldingSettings || { projectTree: {} }
    selectedFiles.value = userSettings?.selectedFiles || { projectFiles: {} }
    settingsLoaded.value = Boolean(userSettings)
    expandedFolders.value = expandedFor(props.project, branchId.value)
    const root = makeNode('', activeRoot())
    ;['ecosystems', 'ecosystems/definitions', 'ecosystems/resources', 'tests', 'tests/features', 'tests/plans', 'tests/resources'].forEach((path) => ensureDir(root, path))
    ;['ecosystems', 'ecosystems/definitions', 'ecosystems/resources', 'tests', 'tests/features', 'tests/plans', 'tests/resources'].forEach((path) => { ensureDir(root, path).required = true })
    const addFolders = (base: string, folders: string[]) => folders.filter((path) => !path.split('/').some((part) => part.startsWith('.'))).forEach((path) => ensureDir(root, `${base}/${path}`))
    addFolders('ecosystems/definitions', definitionFolders)
    addFolders('tests/features', featureFolders)
    addFolders('tests/plans', planFolders)
    addFolders('tests/resources', testResourceFolders)
    addFolders('ecosystems/resources', ecosystemResourceFolders)
    const ownFeatures = features.filter((item) => visible(String(item.featureId || '')))
    const ownPlans = plans.filter((item) => visible(String(item.planId || '')))
    const ownEcosystems = ecosystems.filter((item) => item.ecosystemId.startsWith(`/${activeRoot()}/ecosystems/definitions/`))
    ownFeatures.forEach((item) => addFile(root, { path: projectRelativeId(item.featureId), name: item.featureId.split('/').pop() || '', href: featureHref(item.featureId), icon: 'scroll', title: projectRelativePath(item.featureId, props.project), current: false }))
    ownPlans.forEach((item) => { const plan = item.planId || ''; addFile(root, { path: projectRelativeId(plan), name: plan.split('/').pop() || '', href: planHref(plan), icon: 'file-play', title: projectRelativePath(plan, props.project), current: false }) })
    ownEcosystems.forEach((item) => { const path = projectRelativeId(item.ecosystemId); addFile(root, { path, name: item.ecosystemId.split('/').pop() || '', href: ecosystemHref(item.ecosystemId), icon: 'boxes-linked', title: path, current: false }) })
    resources.filter((item) => !item.path.split('/').some((part) => part.startsWith('.'))).forEach((item) => addFile(root, { path: `tests/resources/${item.path}`, name: item.path.split('/').pop() || '', href: resourceHref('test', item.path), icon: 'file', title: `tests/resources/${item.path}`, size: item.size, current: false }))
    const ecosystemResources = await getProjectResources(resourceId('ecosystem', ''), branchId.value).catch(() => [])
    ecosystemResources.filter((entry) => !entry.path.split('/').some((part) => part.startsWith('.'))).forEach((entry) => addFile(root, { path: `ecosystems/resources/${entry.path}`, name: entry.path.split('/').pop() || '', href: resourceHref('ecosystem', entry.path), icon: 'file', title: `ecosystems/resources/${entry.path}`, size: entry.size, current: false }))
    if (readme) addFile(root, { path: 'README.md', name: 'README.md', href: { path: '/resource-edit', query: { resourceId: `/${props.project}/README.md`, projectId: props.project, branchId: branchId.value } }, icon: 'article', title: 'README.md', size: readme.size, current: false })
    markContentRoot(root, 'ecosystems/definitions', 'ecosystem')
    markContentRoot(root, 'tests/features', 'feature')
    markContentRoot(root, 'tests/plans', 'plan')
    markContentRoot(root, 'ecosystems/resources', 'resource')
    markContentRoot(root, 'tests/resources', 'resource')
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

function projectFolderId(path: string) {
  return `/${props.project}/${path}`
}

function contentName(value: string) {
  return value.trim().toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '')
}

function errorText(error: unknown) {
  return error instanceof Error ? error.message : String(error)
}

function folderName(value: string) {
  const name = value.trim()
  if (!name || name === '.' || name === '..' || !/^[A-Za-z0-9._-]+$/.test(name)) {
    throw new Error('Use letters, digits, dots, underscores or hyphens.')
  }
  return name
}

function openAction(kind: TreeAction, node: TreeNode) {
  menu.value = null
  action.value = kind
  actionNode.value = node
  actionError.value = ''
  actionName.value = kind === 'rename-folder' ? node.name : ''
  actionExtension.value = 'json'
  busy.value = false
  void nextTick(() => actionDialog.value?.showModal())
}

function closeAction() {
  actionDialog.value?.close()
  action.value = null
  actionNode.value = null
}

function openDelete(node: TreeNode) {
  menu.value = null
  deleteNode.value = node
  deleteError.value = ''
  deleteBusy.value = false
  void nextTick(() => deleteDialog.value?.showModal())
}

function closeDelete() {
  deleteDialog.value?.close()
  deleteNode.value = null
}

function renameLocalPaths(oldPath: string, newPath: string) {
  const prefix = `${oldPath}/`
  const replacement = (value: string) => value === oldPath || value.startsWith(prefix)
    ? `${newPath}${value.slice(oldPath.length)}`
    : value
  const currentProject = selectedFiles.value.projectFiles?.[props.project]
  const currentBranch = currentProject?.[branchId.value]
  if (currentBranch) {
    const next = replacement(currentBranch)
    if (next !== currentBranch) {
      const copy = JSON.parse(JSON.stringify(selectedFiles.value)) as SelectedFileSettings
      copy.projectFiles![props.project][branchId.value] = next
      selectedFiles.value = copy
    }
  }
  const expanded = expandedFolders.value.map(replacement)
  if (expanded.some((path, index) => path !== expandedFolders.value[index])) expandedFolders.value = expanded
}

async function submitAction() {
  const node = actionNode.value
  const kind = action.value
  if (!node || !kind) return
  actionError.value = ''
  busy.value = true
  try {
    if (kind === 'create-folder') {
      await createProjectResourceFolder(projectFolderId(`${node.path}/${folderName(actionName.value)}`), branchId.value)
      closeAction()
      await load()
    } else if (kind === 'rename-folder') {
      const name = folderName(actionName.value)
      if (name === node.name) throw new Error('The folder already has that name.')
      const parent = node.path.split('/').slice(0, -1).join('/')
      const newPath = parent ? `${parent}/${name}` : name
      await renameProjectResourceFolder(projectFolderId(node.path), name, branchId.value)
      renameLocalPaths(node.path, newPath)
      await persistTreeState()
      closeAction()
      await load()
    } else if (kind === 'create-file') {
      const name = actionName.value.trim()
      const extension = actionExtension.value.trim().replace(/^\./, '')
      if (!name || name === '.' || name === '..' || !/^[A-Za-z0-9._-]+$/.test(name)) throw new Error('Use letters, digits, dots, underscores or hyphens for the file name.')
      if (!extension || !/^[A-Za-z0-9_-]+$/.test(extension)) throw new Error('Enter a file extension, for example json.')
      const resourceId = projectFolderId(`${node.path}/${name}.${extension}`)
      const branch = branchId.value
      await createProjectResourceFile(resourceId, branch)
      closeAction()
      await load()
      await router.push({ path: '/resource-edit', query: { resourceId, projectId: props.project, branchId: branch } })
    } else {
      const name = contentName(actionName.value)
      if (!name) throw new Error('Enter a name.')
      const path = projectFolderId(`${node.path}/${name}`)
      const branch = branchId.value
      if (kind === 'create-feature') {
        const featureId = `${path}.rfl`
        await createFeatureSource(featureId, `Feature: ${name}\n\n  ${name} feature.\n\nScenario: ${name}\n`, branch)
        closeAction()
        await load()
        await router.push({ path: '/feature-edit', query: { featureId, projectId: props.project, branchId: branch } })
      } else if (kind === 'create-plan') {
        const planId = `${path}.yaml`
        await createPlanSource(planId, `name: ${name}\ndisplayName: ${name}\nfeatures: []\n`, branch)
        closeAction()
        await load()
        await router.push({ path: '/plan-edit', query: { planId, projectId: props.project, branchId: branch } })
      } else {
        const ecosystemId = `${path}.json`
        await createEcosystemSource(ecosystemId, `${JSON.stringify({ ecosystem: { name }, units: {} }, null, 2)}\n`, branch)
        closeAction()
        await load()
        await router.push({ path: '/ecosystem-edit', query: { ecosystemId, workspace: props.project, projectId: props.project, branchId: branch } })
      }
    }
  } catch (e) {
    actionError.value = errorText(e)
  } finally {
    busy.value = false
  }
}

async function deleteFolder() {
  const node = deleteNode.value
  if (!node) return
  deleteError.value = ''
  deleteBusy.value = true
  try {
    await deleteProjectResourceFolder(projectFolderId(node.path), branchId.value)
    closeDelete()
    await load()
  } catch (e) {
    deleteError.value = errorText(e)
  } finally {
    deleteBusy.value = false
  }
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
