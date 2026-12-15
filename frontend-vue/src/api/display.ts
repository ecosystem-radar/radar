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

/** Removes project id and draft workspace from a logical path for display only. */
export function projectRelativePath(path: string, projectId?: string) {
  let relative = path || ''
  if (projectId && relative.startsWith(`${projectId}/`)) {
    relative = relative.slice(projectId.length + 1)
  } else {
    const slash = relative.indexOf('/')
    if (slash > 0 && relative.slice(0, slash).length === 36) relative = relative.slice(slash + 1)
  }
  if (relative.startsWith('.drafts/')) {
    const end = relative.indexOf('/', '.drafts/'.length)
    relative = end > 0 ? relative.slice(end + 1) : ''
  }
  return relative
}
