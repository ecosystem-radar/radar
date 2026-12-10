<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <div class="content faq-content">
    <section class="faq-hero"><h1>F.A.Q.</h1><p class="faq-lead">How radar works, how to drive it from the terminal, and how to connect an agent to the factory.</p></section>
    <div class="faq-doc" v-html="content" />
    <footer class="page-footer"><span>Radar control room</span><span class="footer-sep">·</span><span>documentation</span><span class="footer-spacer"></span><span class="mono">F.A.Q.</span></footer>
  </div>
</template>
<script setup lang="ts">
import content from '../assets/faq-content.html?raw'
</script>
