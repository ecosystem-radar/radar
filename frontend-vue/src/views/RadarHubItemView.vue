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
  <div class="content radar-hub-item-page">
    <div v-if="loading" class="page-loading">Loading extension…</div>
    <div v-else-if="error" class="page-error">{{ error }}</div>
    <div v-else-if="!item" class="radar-hub-empty">
      <span class="radar-hub-empty-icon"><AppIcon name="search" :size="20" /></span>
      <h3>Extension not found</h3>
      <p>It may have been removed from the custom extension repository.</p>
      <RouterLink class="btn btn-ghost" to="/radar-hub">Back to Radar Hub</RouterLink>
    </div>
    <template v-else>
      <div class="radar-hub-crumbs-row">
        <nav class="radar-hub-crumbs" aria-label="Breadcrumb">
          <RouterLink to="/radar-hub">Radar Hub</RouterLink>
          <span>/</span>
          <RouterLink :to="{ path: '/radar-hub', query: { kind: item.kind } }">{{ kindMeta[item.kind].label }}</RouterLink>
          <span>/</span>
          <span>{{ item.title }}</span>
        </nav>
        <RouterLink class="btn btn-ghost btn-sm radar-hub-back" to="/radar-hub"><AppIcon name="arrow" :size="11" /> Back to hub</RouterLink>
      </div>

      <header class="radar-hub-item-head">
        <div class="radar-hub-item-title-row">
          <span class="radar-hub-kind-icon large" :class="item.kind"><AppIcon :name="kindMeta[item.kind].icon" :size="20" /></span>
          <div class="radar-hub-item-heading">
            <div class="radar-hub-detail-kicker">{{ kindMeta[item.kind].singular }} <span>v{{ item.version }}</span></div>
            <h1>{{ item.title }}</h1>
          </div>
          <span class="radar-hub-source-badge large" :class="item.source">{{ item.source === 'custom' ? 'Custom' : 'Built-in' }}</span>
        </div>
        <p class="radar-hub-item-description">{{ item.description }}</p>
        <div v-if="item.tags.length" class="radar-hub-item-tags">
          <span v-for="tag in item.tags" :key="tag" class="radar-hub-tag">#{{ tagLabel(tag) }}</span>
        </div>
      </header>

      <div class="radar-hub-item-layout">
        <article class="radar-hub-item-main">
          <section v-if="usageSnippet" class="radar-hub-item-section first">
            <div class="radar-hub-section-head">
              <h2>{{ usageTitle }}</h2>
              <button class="radar-hub-copy" type="button" @click="copySnippet">{{ copied ? 'Copied' : 'Copy' }}</button>
            </div>
            <ReadOnlyCode :content="usageSnippet" :path="usagePath" compact />
          </section>

          <section v-if="readme" class="radar-hub-item-section">
            <div class="radar-hub-section-head">
              <h2>README <span class="radar-hub-section-hint">README.md</span></h2>
            </div>
            <div class="radar-hub-readme" v-html="readmeHtml"></div>
          </section>

          <section v-if="item.parameters?.length" class="radar-hub-item-section">
            <div class="radar-hub-section-head"><h2>Parameters</h2></div>
            <div class="radar-hub-param-list">
              <div v-for="parameter in item.parameters" :key="parameter.name" class="radar-hub-param-row">
                <span class="radar-hub-param-name">{{ parameter.name }}<em v-if="parameter.required">required</em><code v-if="parameter.type" class="radar-hub-param-type">{{ parameter.type }}</code></span>
                <span class="radar-hub-param-description">{{ parameter.description || 'No description' }}</span>
              </div>
            </div>
          </section>

          <section v-if="item.dependencies?.length" class="radar-hub-item-section">
            <div class="radar-hub-section-head"><h2>Maven dependencies</h2></div>
            <div class="radar-hub-dependency-list">
              <code v-for="dependency in item.dependencies" :key="dependency">{{ dependency }}</code>
            </div>
          </section>

          <section v-if="item.libraries?.length" class="radar-hub-item-section">
            <div class="radar-hub-section-head"><h2>Facility libraries</h2></div>
            <div class="radar-hub-dependency-list">
              <code v-for="library in item.libraries" :key="library">{{ library }}</code>
            </div>
          </section>

          <section v-if="item.kind === 'units' || item.kind === 'steps'" class="radar-hub-item-section">
            <div class="radar-hub-section-head">
              <h2>Definition <span class="radar-hub-section-hint">definition.yaml</span></h2>
            </div>
            <div v-if="sourceLoading" class="radar-hub-source-loading">Loading source…</div>
            <div v-else-if="sourceError" class="radar-hub-source-error">{{ sourceError }}</div>
            <ReadOnlyCode v-else :content="sourceText" path="definition.yaml" />
          </section>

        </article>

        <aside class="radar-hub-item-side">
          <section class="radar-hub-fact-card">
            <h2>Details</h2>
            <dl>
              <div><dt><AppIcon name="shapes" :size="11" /><span>Kind</span></dt><dd>{{ kindMeta[item.kind].singular }}</dd></div>
              <div><dt><AppIcon name="blocks" :size="11" /><span>Source</span></dt><dd><span class="radar-hub-source-badge" :class="item.source">{{ item.source === 'custom' ? 'Custom' : 'Built-in' }}</span></dd></div>
              <div><dt><AppIcon name="tag" :size="11" /><span>Version</span></dt><dd><code>{{ item.version }}</code></dd></div>
              <template v-if="item.kind === 'units'">
                <div><dt><AppIcon name="heart-pulse" :size="11" /><span>Healthcheck</span></dt><dd>{{ item.healthchecked ? 'Enabled' : 'Disabled' }}</dd></div>
                <div><dt><AppIcon name="component" :size="11" /><span>Type</span></dt><dd><code>{{ item.type }}</code></dd></div>
                <div v-if="unitRadarImage" class="radar-hub-fact-radar-image-row"><dt><AppIcon name="container" :size="11" /><span>Radar image</span></dt><dd class="radar-hub-fact-radar-image"><div class="radar-hub-fact-image-ref"><code>{{ unitRadarImage.image }}</code><a v-if="unitRadarImage.source" :href="unitRadarImage.source" target="_blank" rel="nofollow noopener noreferrer">Source <AppIcon name="external-link" :size="9" /></a></div></dd></div>
              </template>
              <template v-if="item.kind === 'steps'">
                <div><dt><AppIcon name="layers" :size="11" /><span>Group</span></dt><dd><code>{{ item.group }}</code></dd></div>
                <div><dt><AppIcon name="component" :size="11" /><span>Type</span></dt><dd><code>{{ item.type || 'step' }}</code></dd></div>
                <div><dt><AppIcon name="sliders-horizontal" :size="11" /><span>Parameters</span></dt><dd>{{ item.parameters?.length || 0 }}</dd></div>
                <div v-if="stepLibraries.length"><dt><AppIcon name="library" :size="11" /><span>{{ stepLibraries.length > 1 ? 'Libraries' : 'Library' }}</span></dt><dd class="radar-hub-fact-libraries"><template v-for="library in stepLibraries" :key="library.reference"><RouterLink v-if="library.item" :to="hubDetailRoute(library.item)"><code>{{ library.reference }}</code></RouterLink><code v-else>{{ library.reference }}</code></template></dd></div>
                <div v-if="stepLibraryLicenses.length"><dt><AppIcon name="scale" :size="11" /><span>{{ stepLibraryLicenses.length > 1 ? 'Library licenses' : 'Library license' }}</span></dt><dd class="radar-hub-fact-licenses"><code v-for="license in stepLibraryLicenses" :key="license">{{ license }}</code></dd></div>
              </template>
              <template v-if="item.kind === 'runtimes'">
                <div><dt><AppIcon name="plug" :size="11" /><span>Port</span></dt><dd><code>{{ item.port }}</code></dd></div>
                <div v-if="item.healthPath"><dt><AppIcon name="activity" :size="11" /><span>Health</span></dt><dd><code>{{ item.healthPath }}</code></dd></div>
                <div v-if="item.executePath"><dt><AppIcon name="circle-play" :size="11" /><span>Execute</span></dt><dd><code>{{ item.executePath }}</code></dd></div>
              </template>
              <div v-if="item.kind === 'libraries'"><dt><AppIcon name="package" :size="11" /><span>Dependencies</span></dt><dd>{{ item.dependencies?.length || 0 }}</dd></div>
              <div v-if="item.kind === 'libraries'"><dt><AppIcon name="scale" :size="11" /><span>{{ itemLicenseLabel }}</span></dt><dd class="radar-hub-fact-licenses"><code v-for="license in item.licenses" :key="license">{{ license }}</code></dd></div>
              <div v-if="item.file"><dt><AppIcon name="file-text" :size="11" /><span>File</span></dt><dd class="radar-hub-fact-file"><code>{{ item.file }}</code></dd></div>
              <div v-if="item.image"><dt><AppIcon name="image" :size="11" /><span>Image</span></dt><dd class="radar-hub-fact-file"><code>{{ item.image }}</code></dd></div>
            </dl>
            <div v-if="unitImageDependencies.length" class="radar-hub-fact-section">
              <div class="radar-hub-fact-section-head"><AppIcon name="images" :size="11" /><h3>Image dependencies</h3></div>
              <div class="radar-hub-fact-dependencies">
                <div v-for="dependency in unitImageDependencies" :key="dependency.image" class="radar-hub-fact-dependency">
                  <div class="radar-hub-fact-dependency-head"><code>{{ dependency.image }}</code><a v-if="dependency.source" :href="dependency.source" target="_blank" rel="nofollow noopener noreferrer">Image page <AppIcon name="external-link" :size="9" /></a></div>
                  <div v-if="dependency.hash" class="radar-hub-fact-dependency-hash"><span>Hash</span><button type="button" :aria-expanded="isHashExpanded(dependency.hash)" :title="isHashExpanded(dependency.hash) ? 'Hide full hash' : 'Show full hash'" @click="toggleHash(dependency.hash)">{{ isHashExpanded(dependency.hash) ? dependency.hash : shortHash(dependency.hash) }}</button></div>
                  <div class="radar-hub-fact-dependency-license"><span>{{ dependency.licenses.length > 1 ? 'Licenses' : 'License' }}</span><div class="radar-hub-fact-license-values"><code v-for="license in dependency.licenses" :key="license">{{ license }}</code></div></div>
                </div>
              </div>
            </div>
            <div v-if="unitSoftwareDependencies.length" class="radar-hub-fact-section radar-hub-fact-section--software">
              <div class="radar-hub-fact-section-head"><AppIcon name="code-xml" :size="11" /><h3>Software dependencies</h3></div>
              <div class="radar-hub-fact-dependencies">
                <div v-for="dependency in unitSoftwareDependencies" :key="dependency.name" class="radar-hub-fact-dependency">
                  <div class="radar-hub-fact-dependency-head"><code>{{ dependency.name }}</code><a v-if="dependency.source" :href="dependency.source" target="_blank" rel="nofollow noopener noreferrer">{{ softwareLinkLabel(dependency.source) }} <AppIcon name="external-link" :size="9" /></a></div>
                  <div class="radar-hub-fact-dependency-license"><span>{{ dependency.licenses.length > 1 ? 'Licenses' : 'License' }}</span><div class="radar-hub-fact-license-values"><code v-for="license in dependency.licenses" :key="license">{{ license }}</code></div></div>
                </div>
              </div>
            </div>
          </section>
        </aside>
      </div>

      <section v-if="related.length" class="radar-hub-related">
        <div class="radar-hub-related-head">
          <div>
            <div class="radar-hub-eyebrow subtle">RELATED</div>
            <h2>More from {{ kindMeta[item.kind].label.toLowerCase() }}</h2>
          </div>
          <RouterLink class="radar-hub-related-link" :to="{ path: '/radar-hub', query: { kind: item.kind } }">
            View all <AppIcon name="arrow-right" :size="10" />
          </RouterLink>
        </div>
        <div class="radar-hub-grid">
          <RouterLink
            v-for="other in related"
            :key="other.id"
            class="radar-hub-card"
            :class="other.kind"
            :to="hubDetailRoute(other)"
          >
            <div class="radar-hub-card-head">
              <span class="radar-hub-kind-icon"><AppIcon :name="kindMeta[other.kind].icon" :size="14" /></span>
              <span class="radar-hub-kind-label">{{ kindMeta[other.kind].singular }}</span>
              <span class="radar-hub-source-badge" :class="other.source">{{ other.source === 'custom' ? 'Custom' : 'Built-in' }}</span>
              <span class="radar-hub-version">v{{ other.version }}</span>
            </div>
            <h3>{{ other.title }}</h3>
            <p class="radar-hub-card-description">{{ other.description }}</p>
            <div class="radar-hub-card-foot">
              <span class="radar-hub-card-meta">{{ other.tags.slice(0, 2).map((tag) => '#' + tagLabel(tag)).join(' ') }}</span>
              <span class="radar-hub-open">Inspect <AppIcon name="arrow-right" :size="10" /></span>
            </div>
          </RouterLink>
        </div>
      </section>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import ReadOnlyCode from '../components/ReadOnlyCode.vue'
import { api } from '../api/client'
import { hubDetailRoute, hubKindMeta as kindMeta, hubTagLabel as tagLabel, loadRadarHub, unitUsageExample } from '../api/hub'
import { renderMarkdown } from '../ui/markdown'
import type { ExtensionKind, HubExtension } from '../api/hub'

const kinds: ExtensionKind[] = ['units', 'steps', 'libraries', 'runtimes']
const route = useRoute()
const items = ref<HubExtension[]>([])
const item = ref<HubExtension | null>(null)
const loading = ref(true)
const error = ref('')
const sourceText = ref('')
const sourceLoading = ref(false)
const sourceError = ref('')
const readme = ref('')
const readmeHtml = computed(() => renderMarkdown(readme.value))
const copied = ref(false)
const expandedHashes = ref<Record<string, boolean>>({})

const itemLicenseLabel = computed(() => ((item.value?.licenses?.length || 0) > 1 ? 'Licenses' : 'License'))
function shortHash(value: string) {
  return value.startsWith('sha256:')
    ? `sha256:${value.slice(7, 19)}…`
    : `${value.slice(0, 12)}…`
}
function isHashExpanded(value: string) {
  return Boolean(expandedHashes.value[value])
}
function toggleHash(value: string) {
  expandedHashes.value = { ...expandedHashes.value, [value]: !expandedHashes.value[value] }
}
function safeSource(source?: string) {
  const value = (source || '').trim()
  return /^https?:\/\//i.test(value) ? value : ''
}
function softwareLinkLabel(source: string) {
  return /^https?:\/\/(?:www\.)?github\.com\//i.test(source) ? 'GitHub' : 'Source'
}
const unitRadarImage = computed(() => {
  if (item.value?.kind !== 'units' || !item.value.radarImage?.image) return null
  return { image: item.value.radarImage.image, source: safeSource(item.value.radarImage.source) }
})
const unitImageDependencies = computed(() => {
  if (item.value?.kind !== 'units') return []
  return (item.value.imageDependencies || []).map((image) => ({
    image: image.image,
    licenses: image.licenses?.length ? image.licenses : ['Unknown'],
    source: safeSource(image.source),
    hash: image.hash || '',
  }))
})
const unitSoftwareDependencies = computed(() => {
  if (item.value?.kind !== 'units') return []
  return (item.value.softwareDependencies || []).map((software) => ({
    name: software.name,
    licenses: software.licenses?.length ? software.licenses : ['Unknown'],
    source: safeSource(software.source),
  }))
})
const stepLibraries = computed(() => {
  const current = item.value
  if (!current || current.kind !== 'steps') return []
  return (current.libraries || []).map((reference) => {
    const separator = reference.lastIndexOf(':')
    const name = separator > 0 ? reference.slice(0, separator) : reference
    const version = separator > 0 ? reference.slice(separator + 1) : ''
    const library = items.value.find((entry) => entry.kind === 'libraries' && entry.name === name && (!version || entry.version === version)) || null
    const licenses = (library?.licenses || []).filter((license) => license && license !== 'undefined')
    return {
      reference,
      item: library,
      licenses: licenses.length ? licenses : library ? ['Unknown'] : [],
    }
  })
})
const stepLibraryLicenses = computed(() => [...new Set(stepLibraries.value.flatMap((library) => library.licenses))])
const usageTitle = computed(() => {
  if (!item.value) return 'Usage'
  if (item.value.kind === 'units') return 'Example'
  if (item.value.kind === 'steps') return 'Usage'
  if (item.value.kind === 'libraries') return 'Use in a step'
  return 'Use in a feature'
})
const usagePath = computed(() => {
  if (!item.value) return 'example.txt'
  if (item.value.kind === 'units') return 'example.json'
  if (item.value.kind === 'libraries') return 'example.yaml'
  return 'example.rfl'
})
const usageSnippet = computed(() => {
  const current = item.value
  if (!current) return ''
  if (current.kind === 'units') return unitUsageExample(current)
  if (current.kind === 'steps') {
    return [
      current.package ? `import ${current.package}@${current.version}` : '',
      current.example || '',
    ].filter(Boolean).join('\n\n')
  }
  if (current.kind === 'libraries') {
    return `libraries:\n  - "${current.name}:${current.version}"`
  }
  return `runtime: ${current.name}@${current.version}`
})
const related = computed(() => {
  const current = item.value
  if (!current) return []
  const sameKind = items.value.filter((other) => other.id !== current.id && other.kind === current.kind)
  const byTag = sameKind.filter((other) => other.tags.some((tag) => current.tags.includes(tag)))
  const pool = byTag.length ? byTag : sameKind
  return [...pool].sort((left, right) => {
    const leftShared = left.tags.filter((tag) => current.tags.includes(tag)).length
    const rightShared = right.tags.filter((tag) => current.tags.includes(tag)).length
    return rightShared - leftShared
      || (right.kind === current.kind ? 1 : 0) - (left.kind === current.kind ? 1 : 0)
      || left.title.localeCompare(right.title)
  }).slice(0, 3)
})

function itemIdFromRoute() {
  const kind = String(route.params.kind || '') as ExtensionKind
  if (!kinds.includes(kind)) return ''
  const first = String(route.params.first || '')
  const second = String(route.params.second || '')
  const third = String(route.params.third || '')
  if (kind === 'units') return `unit:${first}@${second}`
  if (kind === 'steps') return `step:${first}/${second}@${third}`
  if (kind === 'libraries') return `library:${first}@${second}`
  return `runtime:${first}@${second}`
}
function resolvedItem() {
  const id = itemIdFromRoute()
  return id ? items.value.find((entry) => entry.id === id) || null : null
}
async function loadSource(current: HubExtension) {
  if (current.kind !== 'units' && current.kind !== 'steps') return
  sourceLoading.value = true
  sourceError.value = ''
  try {
    const url = current.kind === 'units'
      ? `/hub-api/extensions/units/${encodeURIComponent(current.type || current.title)}/${encodeURIComponent(current.version)}/source`
      : `/hub-api/extensions/steps/${encodeURIComponent(current.group || '')}/${encodeURIComponent(current.name)}/source`
    const data = await api<{ content?: string; readme?: string }>(url)
    if (item.value?.id === current.id) {
      sourceText.value = data.content || 'No definition source.'
      readme.value = data.readme || ''
    }
  } catch (caught) {
    if (item.value?.id === current.id) sourceError.value = caught instanceof Error ? caught.message : String(caught)
  } finally {
    if (item.value?.id === current.id) sourceLoading.value = false
  }
}
async function load() {
  loading.value = true
  error.value = ''
  item.value = null
  sourceText.value = ''
  sourceError.value = ''
  readme.value = ''
  sourceLoading.value = false
  copied.value = false
  expandedHashes.value = {}
  try {
    items.value = await loadRadarHub()
    const found = resolvedItem()
    item.value = found
    if (found) {
      document.title = `Radar · ${found.title}`
      await loadSource(found)
    }
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : String(caught)
  } finally {
    loading.value = false
  }
}
function copySnippet() {
  if (!usageSnippet.value) return
  void navigator.clipboard.writeText(usageSnippet.value).then(() => {
    copied.value = true
    window.setTimeout(() => { copied.value = false }, 1600)
  }).catch(() => { /* clipboard unavailable */ })
}

onMounted(load)
watch(() => route.fullPath, load)
</script>
