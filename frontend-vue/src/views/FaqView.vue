<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="faq-standalone">
    <header class="topbar"><div class="crumbs"><span>Workspace</span><span class="crumb-sep">/</span><strong>F.A.Q.</strong></div><div class="topbar-actions"><RouterLink class="faq-back" to="/projects">Back to workspace</RouterLink></div></header>
    <main class="content faq-content">
      <section class="faq-hero"><h1>F.A.Q.</h1><p class="faq-lead">How radar works, how to drive it from the terminal, and how to connect an agent to the factory. Use the tree on the left to move between pages — every page has its own link, for example <code>/faq#cli</code>.</p></section>
      <div class="faq-shell">
        <aside ref="treeEl" class="faq-tree" v-html="treeHtml" />
        <div class="faq-doc">
          <div v-if="page" v-html="page.html" />
          <div v-else class="vue-empty">Documentation page not found.</div>
          <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>documentation</span><span class="footer-spacer"></span><span class="mono">F.A.Q.</span></footer>
        </div>
      </div>
    </main>
  </div>
</template>
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import pages from '../assets/faq-pages.json'
import treeHtml from '../assets/faq-tree.html?raw'
const treeEl = ref<HTMLElement | null>(null)
const activeId = ref('overview')
const page = computed(() => pages.find((item) => item.id === activeId.value) || pages[0] || null)
function syncHash() {
  const hash = window.location.hash.replace(/^#/, '')
  if (hash && pages.some((item) => item.id === hash)) activeId.value = hash
}
function markTree() {
  if (!treeEl.value) return
  treeEl.value.querySelectorAll('a[href^="#"]').forEach((link) => {
    link.classList.toggle('active', link.getAttribute('href') === `#${activeId.value}`)
  })
}
watch(activeId, () => { nextTick(markTree) })
onMounted(() => { syncHash(); nextTick(markTree); window.addEventListener('hashchange', syncHash) })
onBeforeUnmount(() => window.removeEventListener('hashchange', syncHash))
</script>
<style scoped>
.faq-standalone { min-height: 100vh; }
.faq-shell .faq-doc :deep(.faq-page) { display: block; }
</style>
