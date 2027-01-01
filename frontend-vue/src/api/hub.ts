/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */

import type { RouteLocationRaw } from 'vue-router'
import { api } from './client'
import type { RuntimeEntry } from './types'

export type ExtensionKind = 'units' | 'steps' | 'libraries' | 'runtimes'
export type ExtensionSource = 'builtin' | 'custom'

export const hubKindMeta: Record<ExtensionKind, { label: string; singular: string; icon: string }> = {
  units: { label: 'Units', singular: 'Unit', icon: 'cube' },
  steps: { label: 'Steps', singular: 'Step', icon: 'circle-chevron-right' },
  libraries: { label: 'Libraries', singular: 'Library', icon: 'folder-code' },
  runtimes: { label: 'Runtimes', singular: 'Runtime', icon: 'docker' },
}

const hubTagNames: Record<string, string> = {
  database: 'Database', kafka: 'Kafka', json: 'JSON', xml: 'XML', chromium: 'Chromium',
  http: 'HTTP', vault: 'Vault', redis: 'Redis', mongodb: 'MongoDB', mysql: 'MySQL',
  postgresql: 'PostgreSQL', grpc: 'gRPC', s3: 'S3', ftp: 'FTP', mail: 'Mail',
  body: 'Body', runtime: 'Runtime', assertion: 'Assertion', action: 'Action',
  nosql: 'NoSQL', db: 'DB', mongo: 'Mongo', postgres: 'Postgres', sql: 'SQL', jdbc: 'JDBC',
  rdbms: 'RDBMS', relational: 'Relational', rest: 'REST', api: 'API', web: 'Web', ui: 'UI',
  headless: 'Headless', client: 'Client', server: 'Server', request: 'Request', header: 'Header',
  response: 'Response', data: 'Data', file: 'File', files: 'Files', resource: 'Resource',
  fixture: 'Fixture', mailpit: 'Mailpit', email: 'Email', smtp: 'SMTP', inbox: 'Inbox',
  storage: 'Storage', 'object-storage': 'Object storage', object: 'Object', bucket: 'Bucket',
  secret: 'Secret', secrets: 'Secrets', security: 'Security', config: 'Config', settings: 'Settings',
  kv: 'KV', 'key-value': 'Key-value', cache: 'Cache', 'in-memory': 'In-memory', events: 'Events',
  streaming: 'Streaming', broker: 'Broker', messaging: 'Messaging', message: 'Message',
  queue: 'Queue', unit: 'Unit', library: 'Library', driver: 'Driver', container: 'Container',
  compose: 'Compose', service: 'Service', mock: 'Mock', docker: 'Docker', wait: 'Wait',
  cleanup: 'Cleanup', load: 'Load', navigation: 'Navigation', upload: 'Upload', download: 'Download',
  topic: 'Topic', produce: 'Produce', consume: 'Consume', read: 'Read', write: 'Write',
  insert: 'Insert', update: 'Update', delete: 'Delete', query: 'Query', script: 'Script',
  executor: 'Executor', code: 'Code', python: 'Python', execute: 'Execute', html: 'HTML',
  browser: 'Browser', page: 'Page', document: 'Document', rpc: 'RPC', health: 'Health',
}

export function hubTagLabel(value: string) {
  return hubTagNames[value] || value.replace(/-/g, ' ')
}

export function hubDetailRoute(item: HubExtension): RouteLocationRaw {
  if (item.kind === 'units') {
    return { name: 'radar-hub-item', params: { kind: 'units', first: item.type || item.name, second: item.version } }
  }
  if (item.kind === 'steps') {
    return { name: 'radar-hub-item', params: { kind: 'steps', first: item.group || '', second: item.name, third: item.version } }
  }
  return { name: 'radar-hub-item', params: { kind: item.kind, first: item.name, second: item.version } }
}

export interface HubImage {
  image: string
  licenses: string[]
  source?: string
  hash?: string
}

export interface HubRadarImage {
  image: string
  source?: string
}

export interface HubSoftware {
  name: string
  licenses: string[]
  source?: string
}

export interface HubParameter {
  name: string
  type?: string
  description?: string
  required?: boolean
}

export interface HubExtension {
  id: string
  kind: ExtensionKind
  title: string
  name: string
  version: string
  description: string
  tags: string[]
  source: ExtensionSource
  package?: string
  example?: string
  parameters?: HubParameter[]
  dependencies?: string[]
  licenses?: string[]
  image?: string
  port?: number
  healthPath?: string
  executePath?: string
  healthchecked?: boolean
  group?: string
  type?: string
  file?: string
  libraries?: string[]
  radarImage?: HubRadarImage
  imageDependencies?: HubImage[]
  softwareDependencies?: HubSoftware[]
}

interface UnitDto {
  name: string
  type: string
  version: string
  description?: string
  healthchecked?: boolean
  tags?: string[]
  radarImage?: { image?: string; source?: string }
  imageDependencies?: Array<{ image?: string; licenses?: string[]; source?: string; hash?: string }>
  softwareDependencies?: Array<{ name?: string; licenses?: string[]; source?: string }>
}

interface StepDto {
  name: string
  group: string
  type?: string
  package?: string
  version: string
  description?: string
  tags?: string[]
  stepDefinition?: string[]
  parameters?: HubParameter[]
  file?: string
  libraries?: string[]
  dependencies?: string[]
}

interface LibraryDto {
  name: string
  version: string
  description?: string
  tags?: string[]
  licenses?: string[]
  dependencies?: string[]
  file?: string
}

interface CustomExtensionDto {
  units?: Array<{ type?: string; version?: string }>
  steps?: Array<{ group?: string; name?: string; version?: string }>
  libraries?: Array<{ name?: string; version?: string }>
  runtimes?: Array<{ name?: string; version?: string }>
}

const unitExampleNames: Record<string, string> = {
  'chromium-browser': 'browser',
  'docker-service': 'service',
  'ftp-server': 'ftp',
  'grpc-server': 'grpc',
  'http-rest-server': 'http-server',
  'kafka': 'kafka',
  'mailpit': 'mailpit',
  'mongodb': 'mongodb',
  'mysql-database': 'mysql-db',
  'postgresql-database': 'postgres-db',
  'redis': 'redis',
  's3-server': 's3-server',
  'vault': 'vault',
}

export function unitUsageExample(item: { type?: string; version: string }) {
  const type = item.type || ''
  const name = unitExampleNames[type] || type.replace(/-(?:browser|service|server|database)$/, '') || 'unit'
  return JSON.stringify({ name, type, version: item.version }, null, 2)
}

const tagsOr = (tags: string[] | undefined, fallback: string[]) => tags?.length ? tags : fallback

const key = (...parts: Array<string | undefined>) => parts.map((part) => part || '').join('\u0000')
const kindOrder: Record<ExtensionKind, number> = { units: 0, steps: 1, libraries: 2, runtimes: 3 }

export interface RadarHubSourceData {
  content?: string
  readme?: string
}

export interface RadarHubSource {
  loadCatalog(): Promise<HubExtension[]>
  loadSource(item: HubExtension): Promise<RadarHubSourceData>
}

let radarHubSource: RadarHubSource | null = null

export function setRadarHubSource(source: RadarHubSource | null) {
  radarHubSource = source
}

export async function loadRadarHub(): Promise<HubExtension[]> {
  if (radarHubSource) return radarHubSource.loadCatalog()
  return loadRadarHubFromApi()
}

export async function loadRadarHubSource(item: HubExtension): Promise<RadarHubSourceData> {
  if (radarHubSource) return radarHubSource.loadSource(item)
  if (item.kind === 'units') {
    return api<RadarHubSourceData>(`/hub-api/extensions/units/${encodeURIComponent(item.type || item.title)}/${encodeURIComponent(item.version)}/source`)
  }
  if (item.kind === 'steps') {
    return api<RadarHubSourceData>(`/hub-api/extensions/steps/${encodeURIComponent(item.group || '')}/${encodeURIComponent(item.name)}/source`)
  }
  return {}
}

async function loadRadarHubFromApi(): Promise<HubExtension[]> {
  const [units, steps, libraries, runtimes, custom] = await Promise.all([
    api<UnitDto[]>('/api/units'),
    api<{ steps?: StepDto[] }>('/hub-api/extensions/steps/catalog.json'),
    api<{ libraries?: LibraryDto[] }>('/hub-api/extensions/libraries/catalog.json'),
    api<RuntimeEntry[]>('/api/runtimes'),
    api<CustomExtensionDto>('/hub-api/extensions/custom').catch(() => ({} as CustomExtensionDto)),
  ])

  const customUnits = new Set((custom.units || []).map((entry) => key(entry.type, entry.version)))
  const customSteps = new Set((custom.steps || []).map((entry) => key(entry.group, entry.name, entry.version)))
  const customLibraries = new Set((custom.libraries || []).map((entry) => key(entry.name, entry.version)))
  const customRuntimes = new Set((custom.runtimes || []).map((entry) => key(entry.name, entry.version)))

  const result: HubExtension[] = []

  for (const unit of units) {
    const source = customUnits.has(key(unit.type, unit.version)) ? 'custom' : 'builtin'
    result.push({
      id: `unit:${unit.type}@${unit.version}`,
      kind: 'units',
      title: unit.type,
      name: unit.type,
      version: unit.version,
      description: unit.description || 'No description for this unit.',
      tags: tagsOr(unit.tags, [unit.type]),
      source,
      healthchecked: Boolean(unit.healthchecked),
      type: unit.type,
      radarImage: unit.radarImage?.image
        ? { image: unit.radarImage.image, source: unit.radarImage.source || '' }
        : undefined,
      imageDependencies: (unit.imageDependencies || []).map((image) => ({
        image: image.image || '',
        licenses: (image.licenses || []).filter(Boolean),
        source: image.source || '',
        hash: image.hash || '',
      })).filter((image) => image.image),
      softwareDependencies: (unit.softwareDependencies || []).map((software) => ({
        name: software.name || '',
        licenses: (software.licenses || []).filter(Boolean),
        source: software.source || '',
      })).filter((software) => software.name),
    })
  }

  for (const step of steps.steps || []) {
    const source = customSteps.has(key(step.group, step.name, step.version)) ? 'custom' : 'builtin'
    const fallbackTags = [step.group]
    if (step.type && step.type !== step.group) fallbackTags.push(step.type)
    result.push({
      id: `step:${step.group}/${step.name}@${step.version}`,
      kind: 'steps',
      title: step.name,
      name: step.name,
      version: step.version,
      description: step.description || 'No description for this step.',
      tags: tagsOr(step.tags, fallbackTags),
      source,
      package: step.package,
      example: step.stepDefinition?.[0],
      parameters: step.parameters || [],
      dependencies: step.dependencies || [],
      libraries: step.libraries || [],
      group: step.group,
      type: step.type,
      file: step.file,
    })
  }

  for (const library of libraries.libraries || []) {
    const source = customLibraries.has(key(library.name, library.version)) ? 'custom' : 'builtin'
    result.push({
      id: `library:${library.name}@${library.version}`,
      kind: 'libraries',
      title: library.name,
      name: library.name,
      version: library.version,
      description: library.description || 'Facility library.',
      tags: tagsOr(library.tags, [library.name]),
      source,
      licenses: library.licenses?.length ? library.licenses : ['undefined'],
      dependencies: library.dependencies || [],
      file: library.file,
    })
  }

  for (const runtime of runtimes) {
    const source = !runtime.builtIn || customRuntimes.has(key(runtime.name, runtime.version)) ? 'custom' : 'builtin'
    result.push({
      id: `runtime:${runtime.name}@${runtime.version}`,
      kind: 'runtimes',
      title: runtime.name,
      name: runtime.name,
      version: runtime.version,
      description: runtime.description || 'Test runtime image.',
      tags: tagsOr(runtime.tags, [runtime.name]),
      source,
      image: runtime.image,
      port: runtime.port,
      healthPath: runtime.healthPath,
      executePath: runtime.executePath,
    })
  }

  return result.sort((left, right) => {
    const byKind = kindOrder[left.kind] - kindOrder[right.kind]
    if (byKind) return byKind
    const byTitle = left.title.localeCompare(right.title)
    return byTitle || left.version.localeCompare(right.version)
  })
}
