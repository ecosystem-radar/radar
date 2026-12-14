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
  <div class="editor-tree-node editor-tree-folder" :class="{ 'is-collapsed': isCollapsed }">
    <div class="editor-tree-folder-row" :style="{ '--depth': depth }" @click="$emit('menu', { event: $event, node })">
      <button class="editor-tree-toggle" type="button" :aria-expanded="!isCollapsed" @click.stop="isCollapsed = !isCollapsed"><svg class="editor-tree-chevron" viewBox="0 0 16 16"><path d="M3.5 5.8 8 10.3l4.5-4.5" /></svg></button>
      <AppIcon name="folder" :size="17" tree />
      <span class="editor-tree-folder-name">{{ node.name }}</span>
    </div>
    <div class="editor-tree-children"><div class="editor-tree-children-inner">
      <TreeFolder v-for="dir in node.dirs" :key="dir.path" :node="dir" :depth="depth + 1" :current="current" :collapsed="collapsed" :revision="revision" @menu="$emit('menu', $event)" />
      <RouterLink v-for="file in node.files" :key="file.path" class="project-tree-item editor-tree-file" :class="{ 'is-current': file.current }" :style="{ '--depth': depth + 1 }" :to="file.href" :title="file.title">
        <AppIcon :name="file.icon" :size="13" tree />
        <span class="editor-tree-file-name">{{ file.name }}</span>
        <span v-if="file.size != null" class="editor-tree-file-meta">{{ formatSize(file.size) }}</span>
      </RouterLink>
    </div></div>
  </div>
</template>
<script setup lang="ts">
import { ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'
import { formatSize } from '../api/client'
import type { TreeEntry, TreeNode } from './projectTree'
const props = defineProps<{ node: TreeNode; depth: number; current: string; collapsed: boolean; revision: number }>()
defineEmits<{ menu: [{ event: MouseEvent; node: TreeNode }] }>()
const isCollapsed = ref(props.collapsed)
watch(() => props.revision, () => { isCollapsed.value = props.collapsed })
</script>
