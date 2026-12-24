/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

/** Removes the project id from a logical path for display only. */
export function projectRelativePath(path: string, projectId?: string) {
  let relative = (path || '').replace(/^\/+/, '')
  if (projectId && relative.startsWith(`${projectId}/`)) {
    relative = relative.slice(projectId.length + 1)
  } else {
    const slash = relative.indexOf('/')
    if (slash > 0 && relative.slice(0, slash).length === 36) relative = relative.slice(slash + 1)
  }
  return relative
}

/** The numeric part of a GitLab merge request reference, for example "!6". */
export function mergeRequestLabel(branch: { mergeRequest?: string | null; mergeRequestUrl?: string | null }) {
  const value = branch.mergeRequestUrl || branch.mergeRequest || ''
  const match = value.match(/merge_requests\/(\d+)/)
  return match ? `!${match[1]}` : ''
}

/** Resolves the project id from explicit query or an editor path. */
export function projectIdFromQuery(query: Record<string, unknown>): string {
  const explicit = query.projectId
  if (typeof explicit === 'string' && explicit) return explicit
  for (const key of ['featureId', 'planId', 'ecosystemId', 'resourceId']) {
    const value = query[key]
    if (typeof value !== 'string' || !value) continue
    const project = value.split('/').filter(Boolean)[0]
    if (project) return project
  }
  const workspace = query.workspace
  return typeof workspace === 'string' ? workspace : ''
}
