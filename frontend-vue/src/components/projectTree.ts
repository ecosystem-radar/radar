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

import type { RouteLocationRaw } from 'vue-router'

export interface TreeEntry {
  path: string
  name: string
  href: RouteLocationRaw
  icon: string
  title: string
  size?: number
  current: boolean
}

export interface TreeNode {
  path: string
  name: string
  dirs: TreeNode[]
  files: TreeEntry[]
  resourceScope?: 'test' | 'ecosystem'
  resourceEcosystem?: string
  resourcePath?: string
  canAdd?: boolean
  canDelete?: boolean
}

export function makeNode(path: string, name: string): TreeNode {
  return { path, name, dirs: [], files: [] }
}

export function ensureDir(root: TreeNode, path: string): TreeNode {
  const parts = path.split('/').filter(Boolean)
  let node = root
  let current = ''
  parts.forEach((part) => {
    current = current ? `${current}/${part}` : part
    let child = node.dirs.find((dir) => dir.name === part)
    if (!child) {
      child = makeNode(current, part)
      node.dirs.push(child)
    }
    node = child
  })
  return node
}

export function addFile(root: TreeNode, entry: TreeEntry) {
  const parentPath = entry.path.split('/').slice(0, -1).join('/')
  ensureDir(root, parentPath).files.push(entry)
}

export function markResourceRoot(root: TreeNode, path: string, scope: 'test' | 'ecosystem', ecosystem = '') {
  const node = findNode(root, path)
  if (!node) return
  const walk = (current: TreeNode, relative: string) => {
    current.resourceScope = scope
    current.resourceEcosystem = ecosystem
    current.resourcePath = relative
    current.canAdd = true
    current.canDelete = Boolean(relative)
    current.dirs.forEach((dir) => walk(dir, relative ? `${relative}/${dir.name}` : dir.name))
  }
  walk(node, '')
}

export function findNode(root: TreeNode, path: string): TreeNode | undefined {
  if (!path) return root
  return path.split('/').filter(Boolean).reduce<TreeNode | undefined>((node, part) => node?.dirs.find((dir) => dir.name === part), root)
}

export function sortTree(node: TreeNode) {
  node.dirs.sort((a, b) => a.name.localeCompare(b.name))
  node.files.sort((a, b) => a.path.localeCompare(b.path))
  node.dirs.forEach(sortTree)
}
