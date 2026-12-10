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

<template><div class="content"><section class="hero"><div class="hero-copy"><h1>Attach a local project</h1><p>Projects are attached from the terminal with the Python CLI. It mounts the folder, creates the symlink in Radar's projects folder, and the backend verifies it before saving the project.</p></div></section><section class="panel" style="padding:18px"><div class="eyebrow">COMMAND</div><pre class="add-local-command">./start-cli.sh project attach /path/to/project</pre><p class="vue-muted">The stack must be running. The CLI asks for your account email once.</p></section></div></template>
