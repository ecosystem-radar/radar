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
        <h1>Radar hub</h1>
        <p>
          Search by technology or framework keywords.
        </p>
        <div class="radar-hub-search-wrap">
          <label class="radar-hub-search">
            <AppIcon name="search" :size="16" />
            <input
              ref="searchInput"
              v-model="query"
              type="search"
              placeholder="Search"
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
        <div class="radar-hub-core"><img src="/radar-icon-round.svg" alt=""></div>
        <span class="radar-hub-art-label">extend · compose · verify</span>
      </div>
    </section>

    <section class="radar-hub-toolbar">
      <div class="radar-hub-kind-tabs" role="tablist" aria-label="Extension types">
        <button
          v-for="tab in kindTabs"
          :key="tab.value"
          class="radar-hub-kind-tab"
          :class="[tab.value, { active: selectedKind === tab.value }]"
          type="button"
          role="tab"
          :aria-selected="selectedKind === tab.value"
          @click="setKind(tab.value)"
        >
          <span class="radar-hub-kind-tab-icon">
            <AppIcon :name="tab.value === 'all' ? 'source-all' : kindMeta[tab.value].icon" :size="13" />
          </span>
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
              <span class="radar-hub-source-label">
                <span :class="['radar-hub-source-icon', option.value]"><AppIcon :name="option.icon" :size="13" /></span>
                {{ option.label }}
              </span>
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
            <RouterLink v-if="selectedKind === 'runtimes' && showManageRuntimes" class="btn btn-ghost radar-hub-manage" to="/runtimes-manage">Manage runtimes</RouterLink>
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
          <RouterLink
            v-for="(item, index) in filtered"
            :key="item.id"
            v-reveal="index < initialRevealCount"
            class="radar-hub-card radar-hub-reveal"
            :class="[item.kind, 'reveal-delay-' + (index % 3), { 'has-library': item.kind === 'steps' && Boolean(item.libraries?.length) }]"
            :to="hubDetailRoute(item)"
          >
            <div class="radar-hub-card-head">
              <span class="radar-hub-kind-icon"><AppIcon :name="kindMeta[item.kind].icon" :size="14" /></span>
              <span class="radar-hub-kind-label">{{ kindMeta[item.kind].singular }}</span>
              <span class="radar-hub-source-badge" :class="item.source">{{ item.source === 'custom' ? 'Custom' : 'Built-in' }}</span>
              <span class="radar-hub-version">v{{ item.version }}</span>
            </div>
            <h3>{{ item.title }}</h3>
            <p class="radar-hub-card-description">{{ item.description }}</p>
            <div v-if="cardPreview(item)" class="radar-hub-example" :class="{ terminal: item.kind === 'steps' || item.kind === 'units' }">
              <span v-if="previewLabel(item)" class="radar-hub-example-label">{{ previewLabel(item) }}</span>
              <div v-if="item.kind === 'steps' || item.kind === 'units'" class="radar-hub-terminal-bar" aria-hidden="true">
                <AppIcon name="code" :size="11" />
                <span>{{ item.kind === 'units' ? 'JSON' : 'RFL' }}</span>
              </div>
              <div v-if="item.kind === 'steps' || item.kind === 'units'" class="radar-hub-terminal-body">
                <span v-if="item.kind === 'steps'" class="radar-hub-terminal-prompt" aria-hidden="true"><AppIcon name="chevron-right" :size="11" /></span>
                <pre><HighlightedCode :code="cardPreview(item)" :path="item.kind === 'units' ? 'example.json' : 'step.rfl'" /></pre>
              </div>
              <pre v-else><code>{{ cardPreview(item) }}</code></pre>
            </div>
            <div v-if="item.kind === 'steps' && item.libraries?.length" class="radar-hub-card-library">
              <span>library</span>
              <RouterLink
                v-for="library in item.libraries"
                :key="library"
                class="radar-hub-card-library-link"
                :to="libraryRoute(library)"
                @click.stop
              >{{ library }}</RouterLink>
            </div>
            <div class="radar-hub-card-foot">
              <span class="radar-hub-card-meta">{{ cardMeta(item) }}</span>
              <span class="radar-hub-open">Inspect <AppIcon name="arrow-right" :size="10" /></span>
            </div>
          </RouterLink>
        </div>
      </section>
    </div>

  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import HighlightedCode from '../components/HighlightedCode.vue'
import { hubDetailRoute, hubKindMeta as kindMeta, hubTagLabel as tagLabel, loadRadarHub, unitUsageExample } from '../api/hub'
import type { ExtensionKind, ExtensionSource, HubExtension } from '../api/hub'

const props = withDefaults(defineProps<{ showManageRuntimes?: boolean }>(), { showManageRuntimes: true })
type KindFilter = 'all' | ExtensionKind
type SourceFilter = 'all' | ExtensionSource

const kinds: ExtensionKind[] = ['units', 'steps', 'libraries', 'runtimes']
const initialRevealCount = 20
const sourceOptionsBase: Array<{ value: SourceFilter; label: string; icon: string }> = [
  { value: 'all', label: 'All sources', icon: 'source-all' },
  { value: 'builtin', label: 'Built-in', icon: 'source-builtin' },
  { value: 'custom', label: 'Custom', icon: 'source-custom' },
]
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
function libraryRoute(library: string) {
  const separator = library.lastIndexOf(':')
  const name = separator > 0 ? library.slice(0, separator) : library
  const version = separator > 0 ? library.slice(separator + 1) : ''
  return { name: 'radar-hub-item', params: { kind: 'libraries', first: name, second: version } }
}
function previewLabel(item: HubExtension) {
  if (item.kind === 'units') return ''
  if (item.kind === 'steps') return ''
  if (item.kind === 'libraries') return 'Dependencies'
  return 'Image'
}
function cardPreview(item: HubExtension) {
  if (item.kind === 'units') return unitUsageExample(item)
  if (item.example) return item.example
  if (item.kind === 'libraries') return (item.dependencies || []).slice(0, 3).join('\n') || 'No dependencies declared'
  if (item.kind === 'runtimes') return item.image ? `image: ${item.image}` : ''
  return ''
}
function cardMeta(item: HubExtension) {
  if (item.kind === 'units') return item.healthchecked ? 'healthchecked' : 'unit'
  if (item.kind === 'steps') return `${item.parameters?.length || 0} parameters`
  if (item.kind === 'libraries') return `${item.dependencies?.length || 0} dependencies`
  return item.port ? `port ${item.port}` : 'runtime image'
}
function isEditable(target: EventTarget | null) {
  const element = target as HTMLElement | null
  return Boolean(element && (element.tagName === 'INPUT' || element.tagName === 'TEXTAREA' || element.isContentEditable))
}
function onKeydown(event: KeyboardEvent) {
  if (event.key === '/' && !isEditable(event.target)) {
    event.preventDefault()
    searchInput.value?.focus()
  }
}
let revealObserver: IntersectionObserver | null = null
if (typeof window !== 'undefined' && 'IntersectionObserver' in window
    && !window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
  revealObserver = new IntersectionObserver((entries) => {
    entries.forEach((entry) => {
      if (!entry.isIntersecting) return
      entry.target.setAttribute('data-revealed', 'true')
      revealObserver?.unobserve(entry.target)
    })
  }, { threshold: 0.08, rootMargin: '0px 0px -40px 0px' })
}
function applyReveal(element: HTMLElement, immediate: boolean) {
  if (immediate) {
    element.dataset.revealed = 'true'
    revealObserver?.unobserve(element)
    return
  }
  if (element.dataset.revealed === 'true') return
  if (revealObserver) revealObserver.observe(element)
  else element.dataset.revealed = 'true'
}
const vReveal = {
  beforeMount(element: HTMLElement, binding: { value: unknown }) {
    if (binding.value) element.dataset.revealed = 'true'
  },
  mounted(element: HTMLElement, binding: { value: unknown }) {
    applyReveal(element, Boolean(binding.value))
  },
  updated(element: HTMLElement, binding: { value: unknown }) {
    applyReveal(element, Boolean(binding.value))
  },
  unmounted(element: HTMLElement) {
    revealObserver?.unobserve(element)
  },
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
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  revealObserver?.disconnect()
})
</script>
