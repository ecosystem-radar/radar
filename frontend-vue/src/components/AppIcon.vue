<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <svg class="icon" :viewBox="name === 'boxes' ? '0 0 16 16' : '0 0 24 24'" aria-hidden="true" :style="{ width: size + 'px', height: size + 'px' }">
    <path v-for="(path, index) in icon.paths" :key="index" :d="path" :fill="icon.fill ? 'currentColor' : 'none'" :stroke="icon.fill ? 'none' : 'currentColor'" />
  </svg>
</template>

<script setup lang="ts">
const props = withDefaults(defineProps<{ name: string; size?: number }>(), { size: 16 })
const icons: Record<string, { paths: string[]; fill?: boolean }> = {
  boxes: { fill: true, paths: ['M7.75.07a.5.5 0 0 1 .5 0l3.75 2.14a.5.5 0 0 1 .25.43v4l3.5 2a.5.5 0 0 1 .25.43v4.29a.5.5 0 0 1-.25.43l-3.75 2.14a.5.5 0 0 1-.5 0l-3.5-2-3.5 2a.5.5 0 0 1-.5 0L.25 13.8A.5.5 0 0 1 0 13.36V9.07a.5.5 0 0 1 .25-.43L3.75 6.64V2.64a.5.5 0 0 1 .25-.43zM4.25 7.5 1.5 9.07l2.75 1.57 2.74-1.57zM7.5 9.93l-2.75 1.57v3.14l2.75-1.57zm1 3.14 2.75 1.57v-3.14L8.5 9.93zm.5-4 2.75 1.57 2.74-1.57L11.75 7.5zm2.25-2.43V3.5L8.5 5.08V8.2zM7.5 8.2V5.08L4.75 3.5v3.13zM5.25 2.64 8 4.2l2.75-1.57L8 1.07zM15 9.93l-2.75 1.57v3.14L15 13.07zM3.75 14.64v-3.14L1 9.93v3.14z'] },
  radar: { paths: ['M12 3a9 9 0 1 0 9 9', 'M12 7.5a4.5 4.5 0 1 1-4.5 4.5', 'M12 12l6.3-6.3', 'M12 3a9 9 0 0 1 9 9'] },
  cube: { paths: ['M12 3l8 4.5v9L12 21l-8-4.5v-9L12 3z', 'M4 7.5l8 4.5 8-4.5M12 12v9'] },
  steps: { paths: ['M4.5 4a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM12 10a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM19.5 16a2 2 0 1 0 0 4 2 2 0 0 0 0-4z', 'M6 7.2l4.3 3.3M13.7 13.2l4.3 3.3'] },
  docker: { fill: true, paths: ['M2.2 12.1h13.5c.7 0 1.2.5 1.2 1.2 0 3.5-2.8 6.3-6.3 6.3h-1.1C5 19.6 2.2 16.8 2.2 13.3z', 'M16.6 14.1c1.2.1 2.2.8 2.8 1.9-.9.3-1.8.2-2.5-.1-.2-.6-.3-1.2-.3-1.8z', 'M16.6 12.8c1.1-.8 2.4-.9 3.6-.3-.5 1.1-1.4 1.8-2.5 2'] },
  chat: { paths: ['M4 5h16v11H8l-4 4V5z', 'M8 9h8M8 12.5h5'] },
  article: { paths: ['M6 3h9l3 3v15H6z', 'M15 3v4h4M9 11h6M9 15h6M9 19h4'] },
  settings: { paths: ['M12 8.8a3.2 3.2 0 1 0 0 6.4 3.2 3.2 0 0 0 0-6.4z', 'M19.4 13.5a7.7 7.7 0 0 0 0-3l2-1.5-2-3.4-2.3.9a7.8 7.8 0 0 0-2.6-1.5L14.2 2h-4l-.3 2.5A7.8 7.8 0 0 0 7.3 6L5 5.1 3 8.5l2 1.6a7.7 7.7 0 0 0 0 3l-2 1.5 2 3.4 2.3-.9a7.8 7.8 0 0 0 2.6 1.5l.3 2.5h4l.3-2.5a7.8 7.8 0 0 0 2.6-1.5l2.3.9 2-3.4z'] },
  plus: { paths: ['M12 5v14M5 12h14'] },
  minus: { paths: ['M5 12h14'] },
  x: { paths: ['M6 6l12 12M18 6L6 18'] },
  arrow: { paths: ['M19 12H5M11 18l-6-6 6-6'] },
  play: { fill: true, paths: ['M8 5.5v13l11-6.5-11-6.5z'] },
  save: { paths: ['M5 4h11l3 3v13H5z', 'M8 4v6h8V4M8 20v-6h8v6'] },
  folder: { paths: ['M2.5 5.5h4.2l1.4 1.5h5.4v7h-11z'] },
  feature: { paths: ['M12 3l2.6 6.4L21 12l-6.4 2.6L12 21l-2.6-6.4L3 12l6.4-2.6z'] },
  plan: { paths: ['M6 3h7l4 4v14H6z', 'M13 3v4h4M9 11h6M9 15h6M9 19h4'] },
  ecosystem: { paths: ['M12 3l8 4.5v9L12 21l-8-4.5v-9z', 'M4 7.5l8 4.5 8-4.5M12 12v9'] },
  file: { paths: ['M5 2.5h6l3 3v10H5z', 'M11 2.5v3h3'] },
  engine: { paths: ['M12 8.8a3.2 3.2 0 1 0 0 6.4 3.2 3.2 0 0 0 0-6.4z', 'M19.4 13.5a7.7 7.7 0 0 0 0-3l2-1.5-2-3.4-2.3.9a7.8 7.8 0 0 0-2.6-1.5L14.2 2h-4l-.3 2.5A7.8 7.8 0 0 0 7.3 6L5 5.1 3 8.5l2 1.6a7.7 7.7 0 0 0 0 3l-2 1.5 2 3.4 2.3-.9a7.8 7.8 0 0 0 2.6 1.5l.3 2.5h4l.3-2.5a7.8 7.8 0 0 0 2.6-1.5l2.3.9 2-3.4z'] },
}
const icon = icons[props.name] || icons.file
</script>
