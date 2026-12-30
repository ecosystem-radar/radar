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
  <div class="content radar-hub-page">
    <section class="radar-hub-hero">
      <div class="radar-hub-hero-copy">
        <div class="radar-hub-eyebrow"><span class="radar-hub-pulse"></span>RADAR HUB</div>
        <h1>Everything that powers your tests.</h1>
        <p>
          Browse every unit, step, library and runtime available to your Radar projects.
          Find the right building block, inspect its examples and extend Radar with your own custom code.
        </p>
        <div class="radar-hub-search-wrap">
          <label class="radar-hub-search">
            <AppIcon name="search" :size="16" />
            <input
              ref="searchInput"
              v-model="query"
              type="search"
              placeholder="Search extensions, tags, examples…"
              autocomplete="off"
              aria-label="Search Radar Hub"
            >
            <button v-if="query" class="radar-hub-search-clear" type="button" aria-label="Clear search" @click="query = ''">
              <AppIcon name="x" :size="12" />
            </button>
            <kbd>/</kbd>
          </label>
        </div>
        <div class="radar-hub-stats">
          <div><strong>{{ items.length }}</strong><span>extensions</span></div>
          <div><strong>{{ builtinCount }}</strong><span>built-in</span></div>
          <div><strong>{{ customCount }}</strong><span>custom</span></div>
          <div><strong>{{ loadedKinds }}</strong><span>types</span></div>
        </div>
      </div>
      <div class="radar-hub-art" aria-hidden="true">
        <div class="radar-hub-orbit orbit-one"></div>
        <div class="radar-hub-orbit orbit-two"></div>
        <div class="radar-hub-orbit orbit-three"></div>
        <div class="radar-hub-sweep"></div>
        <div class="radar-hub-core"><AppIcon name="radar" :size="92" /></div>
        <span class="radar-hub-art-label">extend · compose · verify</span>
      </div>
    </section>

    <section class="radar-hub-toolbar">
      <div class="radar-hub-kind-tabs" role="tablist" aria-label="Extension types">
        <button
          v-for="tab in kindTabs"
          :key="tab.value"
          class="radar-hub-kind-tab"
          :class="{ active: selectedKind === tab.value }"
          type="button"
          role="tab"
          :aria-selected="selectedKind === tab.value"
          @click="setKind(tab.value)"
        >
          <AppIcon v-if="tab.value !== 'all'" :name="kindMeta[tab.value].icon" :size="13" />
          <span>{{ tab.label }}</span>
          <b>{{ tab.count }}</b>
        </button>
      </div>
      <span class="radar-hub-result-count">{{ resultSummary }}</span>
    </section>

    <div class="radar-hub-body">
      <aside class="radar-hub-facets">
        <div class="radar-hub-facet-head">
          <span>FILTERS</span>
          <button v-if="hasFilters" class="radar-hub-reset" type="button" @click="resetFilters">Reset</button>
        </div>
        <section class="radar-hub-facet-section">
          <h3>Source</h3>
          <div class="radar-hub-source-list">
            <button
              v-for="option in sourceOptions"
              :key="option.value"
              class="radar-hub-source-option"
              :class="{ active: selectedSource === option.value }"
              type="button"
              @click="setSource(option.value)"
            >
              <span><i :class="['radar-hub-source-dot', option.value]"></i>{{ option.label }}</span>
              <b>{{ option.count }}</b>
            </button>
          </div>
        </section>
        <section class="radar-hub-facet-section">
          <h3>Tags</h3>
          <div v-if="tagCounts.length" class="radar-hub-tag-list">
            <button
              v-for="tag in tagCounts"
              :key="tag.name"
              class="radar-hub-tag-filter"
              :class="{ active: selectedTag === tag.name }"
              type="button"
              @click="toggleTag(tag.name)"
            >
              #{{ tagLabel(tag.name) }} <b>{{ tag.count }}</b>
            </button>
          </div>
          <p v-else class="radar-hub-facet-empty">No tags yet.</p>
        </section>
      </aside>

      <section class="radar-hub-results">
        <div class="radar-hub-results-head">
          <div>
            <div class="radar-hub-eyebrow subtle">CATALOG</div>
            <h2>{{ resultTitle }}</h2>
          </div>
          <div class="radar-hub-results-actions">
            <RouterLink v-if="selectedKind === 'runtimes'" class="btn btn-ghost radar-hub-manage" to="/runtimes-manage">Manage runtimes</RouterLink>
            <button v-if="hasFilters" class="radar-hub-reset inline" type="button" @click="resetFilters">Clear filters</button>
          </div>
        </div>
        <div v-if="error" class="page-error">{{ error }}</div>
        <div v-if="loading" class="radar-hub-grid">
          <div v-for="index in 8" :key="index" class="radar-hub-card radar-hub-skeleton">
            <span></span><span></span><span></span><span></span>
          </div>
        </div>
        <div v-else-if="!filtered.length" class="radar-hub-empty">
          <span class="radar-hub-empty-icon"><AppIcon name="search" :size="20" /></span>
          <h3>No extensions found</h3>
          <p>Try another search or clear the active filters.</p>
          <button v-if="hasFilters" class="btn btn-ghost" type="button" @click="resetFilters">Clear filters</button>
        </div>
        <div v-else class="radar-hub-grid">
          <button
            v-for="item in filtered"
            :key="item.id"
            class="radar-hub-card"
            :class="item.kind"
            type="button"
            @click="openDetail(item)"
          >
            <div class="radar-hub-card-head">
              <span class="radar-hub-kind-icon"><AppIcon :name="kindMeta[item.kind].icon" :size="14" /></span>
              <span class="radar-hub-kind-label">{{ kindMeta[item.kind].singular }}</span>
              <span class="radar-hub-source-badge" :class="item.source">{{ item.source === 'custom' ? 'Custom' : 'Built-in' }}</span>
              <span class="radar-hub-version">v{{ item.version }}</span>
            </div>
            <h3>{{ item.title }}</h3>
            <p class="radar-hub-card-description">{{ item.description }}</p>
            <div v-if="item.tags.length" class="radar-hub-card-tags">
              <span v-for="tag in item.tags" :key="tag" class="radar-hub-tag">#{{ tagLabel(tag) }}</span>
            </div>
            <div v-if="cardPreview(item)" class="radar-hub-example">
              <span class="radar-hub-example-label">{{ previewLabel(item) }}</span>
              <pre><code>{{ cardPreview(item) }}</code></pre>
            </div>
            <div class="radar-hub-card-foot">
              <span class="radar-hub-card-meta">{{ cardMeta(item) }}</span>
              <span class="radar-hub-open">Inspect <AppIcon name="arrow-right" :size="10" /></span>
            </div>
          </button>
        </div>
      </section>
    </div>

    <Teleport to="body">
      <div v-if="selected" class="radar-hub-detail-backdrop" @click.self="closeDetail">
        <aside class="radar-hub-detail" :class="selected.kind" role="dialog" aria-modal="true" aria-labelledby="radar-hub-detail-title">
          <header class="radar-hub-detail-head">
            <span class="radar-hub-kind-icon large"><AppIcon :name="kindMeta[selected.kind].icon" :size="18" /></span>
            <div class="radar-hub-detail-title">
              <div class="radar-hub-detail-kicker">{{ kindMeta[selected.kind].singular }} <span>v{{ selected.version }}</span></div>
              <h2 id="radar-hub-detail-title">{{ selected.title }}</h2>
            </div>
            <span class="radar-hub-source-badge" :class="selected.source">{{ selected.source === 'custom' ? 'Custom' : 'Built-in' }}</span>
            <button class="radar-hub-close" type="button" aria-label="Close detail" @click="closeDetail"><AppIcon name="x" :size="15" /></button>
          </header>
          <div class="radar-hub-detail-body">
            <p class="radar-hub-detail-description">{{ selected.description }}</p>
            <div v-if="selected.tags.length" class="radar-hub-detail-tags">
              <span v-for="tag in selected.tags" :key="tag" class="radar-hub-tag">#{{ tagLabel(tag) }}</span>
            </div>

            <div v-if="selected.kind === 'units'" class="radar-hub-detail-facts">
              <span><b>Healthcheck</b> {{ selected.healthchecked ? 'enabled' : 'disabled' }}</span>
              <span><b>Type</b> {{ selected.type }}</span>
            </div>
            <div v-if="selected.kind === 'steps'" class="radar-hub-detail-facts">
              <span><b>Group</b> {{ selected.group }}</span>
              <span><b>Type</b> {{ selected.type || 'step' }}</span>
              <span><b>Parameters</b> {{ selected.parameters?.length || 0 }}</span>
            </div>
            <div v-if="selected.kind === 'runtimes'" class="radar-hub-detail-facts">
              <span><b>Image</b> {{ selected.image }}</span>
              <span><b>Port</b> {{ selected.port }}</span>
              <span v-if="selected.healthPath"><b>Health</b> {{ selected.healthPath }}</span>
              <span v-if="selected.executePath"><b>Execute</b> {{ selected.executePath }}</span>
            </div>
            <div v-if="selected.kind === 'libraries'" class="radar-hub-detail-facts">
              <span><b>Dependencies</b> {{ selected.dependencies?.length || 0 }}</span>
              <span v-if="selected.file"><b>File</b> {{ selected.file }}</span>
            </div>

            <section v-if="detailPreview(selected)" class="radar-hub-detail-section">
              <h3>{{ previewLabel(selected) }}</h3>
              <pre class="radar-hub-code"><code>{{ detailPreview(selected) }}</code></pre>
            </section>

            <section v-if="selected.parameters?.length" class="radar-hub-detail-section">
              <h3>Parameters</h3>
              <div class="radar-hub-param-list">
                <div v-for="parameter in selected.parameters" :key="parameter.name" class="radar-hub-param-row">
                  <span class="radar-hub-param-name">{{ parameter.name }}<em v-if="parameter.required">required</em></span>
                  <span class="radar-hub-param-description">{{ parameter.description || 'No description' }}</span>
                </div>
              </div>
            </section>

            <section v-if="selected.dependencies?.length" class="radar-hub-detail-section">
              <h3>Maven dependencies</h3>
              <div class="radar-hub-dependency-list">
                <code v-for="dependency in selected.dependencies" :key="dependency">{{ dependency }}</code>
              </div>
            </section>

            <section v-if="selected.libraries?.length" class="radar-hub-detail-section">
              <h3>Facility libraries</h3>
              <div class="radar-hub-dependency-list">
                <code v-for="library in selected.libraries" :key="library">{{ library }}</code>
              </div>
            </section>

            <section v-if="selected.kind === 'units' || selected.kind === 'steps'" class="radar-hub-detail-section">
              <h3>Source <span class="radar-hub-section-hint">definition.yaml</span></h3>
              <div v-if="detailSourceLoading" class="radar-hub-source-loading">Loading source…</div>
              <div v-else-if="detailSourceError" class="radar-hub-source-error">{{ detailSourceError }}</div>
              <pre v-else class="radar-hub-code"><code>{{ detailSource }}</code></pre>
            </section>
          </div>
          <footer class="radar-hub-detail-foot">
            <span class="radar-hub-detail-file">{{ selected.kind === 'runtimes' ? selected.image : selected.file || selected.type }}</span>
            <button class="btn btn-ghost" type="button" @click="closeDetail">Close</button>
          </footer>
        </aside>
      </div>
    </Teleport>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { api } from '../api/client'
import { loadRadarHub } from '../api/hub'
import type { ExtensionKind, ExtensionSource, HubExtension } from '../api/hub'

type KindFilter = 'all' | ExtensionKind
type SourceFilter = 'all' | ExtensionSource

const kindMeta: Record<ExtensionKind, { label: string; singular: string; icon: string }> = {
  units: { label: 'Units', singular: 'Unit', icon: 'cube' },
  steps: { label: 'Steps', singular: 'Step', icon: 'test-step' },
  libraries: { label: 'Libraries', singular: 'Library', icon: 'file' },
  runtimes: { label: 'Runtimes', singular: 'Runtime', icon: 'docker' },
}
const kinds: ExtensionKind[] = ['units', 'steps', 'libraries', 'runtimes']
const sourceOptionsBase: Array<{ value: SourceFilter; label: string }> = [
  { value: 'all', label: 'All sources' },
  { value: 'builtin', label: 'Built-in' },
  { value: 'custom', label: 'Custom' },
]
const tagNames: Record<string, string> = {
  database: 'Database', kafka: 'Kafka', json: 'JSON', xml: 'XML', chromium: 'Chromium',
  http: 'HTTP', vault: 'Vault', redis: 'Redis', mongodb: 'MongoDB', mysql: 'MySQL',
  postgresql: 'PostgreSQL', grpc: 'gRPC', s3: 'S3', ftp: 'FTP', mail: 'Mail',
  body: 'Body', runtime: 'Runtime', assertion: 'Assertion', action: 'Action',
}

const route = useRoute()
const requestedKind = String(route.query.kind || '')
const initialKind: KindFilter = kinds.includes(requestedKind as ExtensionKind) ? requestedKind as ExtensionKind : 'all'

const items = ref<HubExtension[]>([])
const loading = ref(true)
const error = ref('')
const query = ref('')
const selectedKind = ref<KindFilter>(initialKind)
const selectedSource = ref<SourceFilter>('all')
const selectedTag = ref('')
const selected = ref<HubExtension | null>(null)
const detailSource = ref('')
const detailSourceLoading = ref(false)
const detailSourceError = ref('')
const searchInput = ref<HTMLInputElement | null>(null)

const builtinCount = computed(() => items.value.filter((item) => item.source === 'builtin').length)
const customCount = computed(() => items.value.filter((item) => item.source === 'custom').length)
const loadedKinds = computed(() => new Set(items.value.map((item) => item.kind)).size)
const kindTabs = computed(() => [
  { value: 'all' as const, label: 'All', count: items.value.length },
  ...kinds.map((kind) => ({ value: kind, label: kindMeta[kind].label, count: items.value.filter((item) => item.kind === kind).length })),
])
const itemsForKind = computed(() => selectedKind.value === 'all' ? items.value : items.value.filter((item) => item.kind === selectedKind.value))
const sourceOptions = computed(() => sourceOptionsBase.map((option) => ({
  ...option,
  count: option.value === 'all'
    ? itemsForKind.value.length
    : itemsForKind.value.filter((item) => item.source === option.value).length,
})))
const tagCounts = computed(() => {
  const counts = new Map<string, number>()
  itemsForKind.value.forEach((item) => item.tags.forEach((tag) => counts.set(tag, (counts.get(tag) || 0) + 1)))
  return [...counts.entries()]
    .map(([name, count]) => ({ name, count }))
    .sort((left, right) => right.count - left.count || left.name.localeCompare(right.name))
})
const queryTokens = computed(() => query.value.trim().toLowerCase().split(/\s+/).filter(Boolean))
const filtered = computed(() => items.value.filter((item) => {
  if (selectedKind.value !== 'all' && item.kind !== selectedKind.value) return false
  if (selectedSource.value !== 'all' && item.source !== selectedSource.value) return false
  if (selectedTag.value && !item.tags.includes(selectedTag.value)) return false
  if (!queryTokens.value.length) return true
  const haystack = [
    item.title, item.name, item.version, item.description, item.example || '', item.image || '',
    item.group || '', item.type || '', item.source, ...item.tags,
    ...(item.parameters || []).flatMap((parameter) => [parameter.name, parameter.description || '']),
    ...(item.dependencies || []),
  ].join(' ').toLowerCase()
  return queryTokens.value.every((token) => haystack.includes(token))
}))
const hasFilters = computed(() => Boolean(query.value.trim()) || selectedKind.value !== 'all'
  || selectedSource.value !== 'all' || Boolean(selectedTag.value))
const resultSummary = computed(() => loading.value
  ? 'Loading catalog…'
  : filtered.value.length === items.value.length
    ? `${items.value.length} extensions`
    : `${filtered.value.length} of ${items.value.length} extensions`)
const resultTitle = computed(() => selectedKind.value === 'all'
  ? 'All extensions'
  : kindMeta[selectedKind.value].label)

function tagLabel(value: string) {
  return tagNames[value] || value.replace(/-/g, ' ')
}
function setKind(value: KindFilter) {
  selectedKind.value = value
  if (selectedTag.value && !tagCounts.value.some((tag) => tag.name === selectedTag.value)) selectedTag.value = ''
}
function setSource(value: SourceFilter) {
  selectedSource.value = value
}
function toggleTag(name: string) {
  selectedTag.value = selectedTag.value === name ? '' : name
}
function resetFilters() {
  query.value = ''
  selectedKind.value = 'all'
  selectedSource.value = 'all'
  selectedTag.value = ''
}
function previewLabel(item: HubExtension) {
  if (item.kind === 'units') return 'Example'
  if (item.kind === 'steps') return 'Template'
  if (item.kind === 'libraries') return 'Dependencies'
  return 'Image'
}
function cardPreview(item: HubExtension) {
  if (item.example) return item.example
  if (item.kind === 'libraries') return (item.dependencies || []).slice(0, 3).join('\n') || 'No dependencies declared'
  if (item.kind === 'runtimes') return item.image ? `image: ${item.image}` : ''
  return ''
}
function detailPreview(item: HubExtension) {
  return cardPreview(item)
}
function cardMeta(item: HubExtension) {
  if (item.kind === 'units') return item.healthchecked ? 'healthchecked' : 'unit'
  if (item.kind === 'steps') return `${item.parameters?.length || 0} parameters`
  if (item.kind === 'libraries') return `${item.dependencies?.length || 0} dependencies`
  return item.port ? `port ${item.port}` : 'runtime image'
}
function openDetail(item: HubExtension) {
  selected.value = item
  detailSource.value = ''
  detailSourceError.value = ''
  if (item.kind === 'units' || item.kind === 'steps') void loadDetailSource(item)
}
function closeDetail() {
  selected.value = null
  detailSource.value = ''
  detailSourceError.value = ''
  detailSourceLoading.value = false
}
async function loadDetailSource(item: HubExtension) {
  detailSourceLoading.value = true
  try {
    const url = item.kind === 'units'
      ? `/hub-api/extensions/units/${encodeURIComponent(item.type || item.title)}/${encodeURIComponent(item.version)}/source`
      : `/hub-api/extensions/steps/${encodeURIComponent(item.group || '')}/${encodeURIComponent(item.name)}/source`
    const data = await api<{ content?: string }>(url)
    if (selected.value?.id === item.id) detailSource.value = data.content || 'No definition source.'
  } catch (caught) {
    if (selected.value?.id === item.id) detailSourceError.value = caught instanceof Error ? caught.message : String(caught)
  } finally {
    if (selected.value?.id === item.id) detailSourceLoading.value = false
  }
}
function isEditable(target: EventTarget | null) {
  const element = target as HTMLElement | null
  return Boolean(element && (element.tagName === 'INPUT' || element.tagName === 'TEXTAREA' || element.isContentEditable))
}
function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && selected.value) {
    closeDetail()
    return
  }
  if (event.key === '/' && !isEditable(event.target)) {
    event.preventDefault()
    searchInput.value?.focus()
  }
}
onMounted(async () => {
  window.addEventListener('keydown', onKeydown)
  try {
    items.value = await loadRadarHub()
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : String(caught)
  } finally {
    loading.value = false
  }
})
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>
