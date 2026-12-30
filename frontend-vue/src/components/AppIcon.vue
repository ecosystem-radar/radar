<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <svg :class="['icon', { 'editor-tree-icon': tree }]" :viewBox="viewBox" aria-hidden="true" :style="{ width: size + 'px', height: size + 'px' }" v-html="markup" />
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { navIcons } from './navIcons'
const props = withDefaults(defineProps<{ name: string; size?: number; tree?: boolean }>(), { size: 16, tree: false })
const icons: Record<string, { paths: string[]; fill?: boolean; viewBox?: string }> = {
  search: { paths: ['M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14z', 'M16 16l5 5'] },
  plus: { paths: ['M12 5v14M5 12h14'] },
  minus: { paths: ['M5 12h14'] },
  x: { paths: ['M6 6l12 12M18 6L6 18'] },
  arrow: { paths: ['M19 12H5M11 18l-6-6 6-6'] },
  'arrow-up': { paths: ['M12 19V5M5 12l7-7 7 7'] },
  'arrow-down': { paths: ['M12 5v14M5 12l7 7 7-7'] },
  'merge-request': { paths: ['M5 4v16', 'M19 4v3a8 8 0 0 1-8 8H5', 'M8 12l-3 3 3 3'] },
  trash: { paths: ['M4 7h16M9 7V5h6v2M6 7l1 12h10l1-12M10 11v5M14 11v5'] },
  branch: { paths: ['M6 3v15', 'M18 3a3 3 0 1 0 0 6 3 3 0 0 0 0-6z', 'M6 15a3 3 0 1 0 0 6 3 3 0 0 0 0-6z', 'M18 9a9 9 0 0 1-9 9'] },
  'chevrons-up': { paths: ['M6 4l6 6 6-6', 'M6 20l6-6 6 6'] },
  'chevrons-down': { paths: ['M6 10l6-6 6 6', 'M6 14l6 6 6-6'] },
  'arrow-right': { paths: ['M5 12h14M13 6l6 6-6 6'] },
  play: { fill: true, paths: ['M8 5.5v13l11-6.5-11-6.5z'] },
  check: { paths: ['M5 12.5l4.5 4.5L19 6.5'] },
  'check2-all': { fill: true, viewBox: '0 0 16 16', paths: ['M12.354 4.354a.5.5 0 0 0-.708-.708L5 10.293 1.854 7.146a.5.5 0 1 0-.708.708l3.5 3.5a.5.5 0 0 0 .708 0zm-4.208 7-.896-.897.707-.707.543.543 6.646-6.647a.5.5 0 0 1 .708.708l-7 7a.5.5 0 0 1-.708 0', 'm5.354 7.146.896.897-.707.707-.897-.896a.5.5 0 1 1 .708-.708'] },
  floppy2: { fill: true, viewBox: '0 0 16 16', paths: ['M1.5 0h11.586a1.5 1.5 0 0 1 1.06.44l1.415 1.414A1.5 1.5 0 0 1 16 2.914V14.5a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 0 14.5v-13A1.5 1.5 0 0 1 1.5 0M1 1.5v13a.5.5 0 0 0 .5.5H2v-4.5A1.5 1.5 0 0 1 3.5 9h9a1.5 1.5 0 0 1 1.5 1.5V15h.5a.5.5 0 0 0 .5-.5V2.914a.5.5 0 0 0-.146-.353l-1.415-1.415A.5.5 0 0 0 13.086 1H13v3.5A1.5 1.5 0 0 1 11.5 6h-7A1.5 1.5 0 0 1 3 4.5V1H1.5a.5.5 0 0 0-.5.5m9.5-.5a.5.5 0 0 0-.5.5v3a.5.5 0 0 0 .5.5h1a.5.5 0 0 0 .5-.5v-3a.5.5 0 0 0-.5-.5z'] },
  chevron: { paths: ['M9 5l7 7-7 7'] },
  save: { paths: ['M5 4h11l3 3v13H5z', 'M8 4v6h8V4M8 20v-6h8v6'] },
  pin: { paths: ['M9 3h6l-1 5 3 3v2h-5v7l-1 1-1-1v-7H5v-2l3-3z'] },
  folder: { paths: ['M2.5 5.5h4l1.4 1.5h5.6v7h-11z'] },
  'folder-tree': { paths: ['M3 6h5l2 2h11v10H3z'] },
  'folder-tree-filled': { fill: true, paths: ['M3 6h5l2 2h11v10H3z'] },
  'hard-drive': { paths: ['M4 5.5h16v13H4z', 'M4 14h16', 'M7.5 16.5h1', 'M10.5 16.5h1'] },
  'folder-filled': { fill: true, paths: ['M2.5 5.5h4l1.4 1.5h5.6v7h-11z'] },
  file: { paths: ['M5 2.5h6l3 3v10H5z', 'M11 2.5v3h3'] },
  feature: { paths: ['M12 3l2.6 6.4L21 12l-6.4 2.6L12 21l-2.6-6.4L3 12l6.4-2.6z'] },
  scroll: { paths: ['M7 4h12v15H7z', 'M7 4a2 2 0 0 0-2 2v1h2M19 19a2 2 0 0 0 2-2v-1h-2M10 9h6M10 13h6M10 17h4'] },
  plan: { paths: ['M6 3h7l4 4v14H6z', 'M13 3v4h4M9 11h6M9 15h6M9 19h4'] },
  'file-play': { paths: ['M6 3h8l4 4v14H6z', 'M14 3v4h4', 'M10 11l5 3-5 3z'] },
  ecosystem: { paths: ['M12 3l8 4.5v9L12 21l-8-4.5v-9z', 'M4 7.5l8 4.5 8-4.5M12 12v9'] },
  engine: { paths: ['M12 8.8a3.2 3.2 0 1 0 0 6.4 3.2 3.2 0 0 0 0-6.4z', 'M19.4 13.5a7.7 7.7 0 0 0 0-3l2-1.5-2-3.4-2.3.9a7.8 7.8 0 0 0-2.6-1.5L14.2 2h-4l-.3 2.5A7.8 7.8 0 0 0 7.3 6L5 5.1 3 8.5l2 1.6a7.7 7.7 0 0 0 0 3l-2 1.5 2 3.4 2.3-.9a7.8 7.8 0 0 0 2.6 1.5l.3 2.5h4l.3-2.5a7.8 7.8 0 0 0 2.6-1.5l2.3.9 2-3.4z'] },
  // Lucide icons (ISC License); see public/icons/LICENSE-LUCIDE.txt.
  code: { paths: ['m16 18 6-6-6-6', 'm8 6-6 6 6 6'] },
  terminal: { paths: ['M12 19h8', 'm4 17 6-6-6-6'] },
  'source-all': { paths: ['M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z', 'M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12', 'M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17'] },
  'source-builtin': { paths: ['M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8', 'M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z'] },
  'source-custom': { paths: ['M15.39 4.39a1 1 0 0 0 1.68-.474 2.5 2.5 0 1 1 3.014 3.015 1 1 0 0 0-.474 1.68l1.683 1.682a2.414 2.414 0 0 1 0 3.414L19.61 15.39a1 1 0 0 1-1.68-.474 2.5 2.5 0 1 0-3.014 3.015 1 1 0 0 1 .474 1.68l-1.683 1.682a2.414 2.414 0 0 1-3.414 0L8.61 19.61a1 1 0 0 0-1.68.474 2.5 2.5 0 1 1-3.014-3.015 1 1 0 0 0 .474-1.68l-1.683-1.682a2.414 2.414 0 0 1 0-3.414L4.39 8.61a1 1 0 0 1 1.68.474 2.5 2.5 0 1 0 3.014-3.015 1 1 0 0 1-.474-1.68l1.683-1.682a2.414 2.414 0 0 1 3.414 0z'] },
}
const icon = computed(() => navIcons[props.name] || null)
const viewBox = computed(() => icon.value?.viewBox || icons[props.name]?.viewBox || '0 0 24 24')
const markup = computed(() => {
  if (icon.value) return icon.value.svg
  const entry = icons[props.name] || icons.file
  return entry.paths.map((path) => `<path d="${path}" fill="${entry.fill ? 'currentColor' : 'none'}" stroke="${entry.fill ? 'none' : 'currentColor'}" />`).join('')
})
</script>
