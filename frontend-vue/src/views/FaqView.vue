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
  <div class="content">
    <section class="faq-hero"><h1>F.A.Q.</h1><p class="faq-lead">How Radar works, how to run features and how to connect projects.</p></section>
    <div class="vue-grid-two">
      <section class="panel" style="padding:18px"><div class="eyebrow">GETTING STARTED</div><h2>Create a project</h2><p class="vue-muted">Use the CLI to initialize a project, then import its Git repository with the URL and token.</p><pre class="faq-code">radar gitlab-init
git add .
git commit -m "Add radar project"
git push</pre></section>
      <section class="panel" style="padding:18px"><div class="eyebrow">FEATURES</div><h2>Run a feature</h2><p class="vue-muted">Features are RFL files under tests/features. Plans group features and their ecosystems.</p><pre class="faq-code">radar feature ls
radar plan run radar/radar-full-testing.yaml</pre></section>
    </div>
    <section class="panel" style="margin-top:14px;padding:18px"><div class="eyebrow">PROJECT EXPLORER</div><h2>Edit files</h2><p class="vue-muted">The left tree mirrors the project folders. Features, plans and ecosystems open their editors; other files open the resource editor.</p></section>
  </div>
</template>
