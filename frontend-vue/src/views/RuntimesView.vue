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
    <section class="hero"><div class="hero-copy"><h1>Runtimes</h1><p class="hero-sub">Test runtime images available to feature files.</p></div></section>
    <div v-if="error" class="page-error">{{ error }}</div>
    <section class="panel runtime-panel"><div class="runtime-panel-head"><div><div class="eyebrow">AVAILABLE</div><h2>Runtime images</h2></div><span class="soft-pill">{{ runtimes.length }} runtime{{ runtimes.length === 1 ? '' : 's' }}</span></div>
      <div class="runtime-table-wrap"><table class="runtime-table"><thead><tr><th>Name / version</th><th>Image</th><th>Port</th><th>Description</th><th>Source</th><th></th></tr></thead><tbody><tr v-for="runtime in runtimes" :key="runtime.id"><td><code>{{ runtime.name }}</code><br><span class="runtime-built-in">@{{ runtime.version }}</span></td><td><code>{{ runtime.image }}</code></td><td>{{ runtime.port }}</td><td>{{ runtime.description || 'n/a' }}</td><td><span :class="runtime.builtIn ? 'runtime-built-in' : 'runtime-custom'">{{ runtime.builtIn ? 'build' : 'custom' }}</span></td><td><button v-if="!runtime.builtIn" class="runtime-delete" type="button" title="Delete runtime" @click="remove(runtime)">delete</button></td></tr></tbody></table></div>
    </section>
    <section class="panel runtime-panel"><div class="runtime-panel-head"><div><div class="eyebrow">ADD</div><h2>Custom runtime</h2></div></div><form class="runtime-form" @submit.prevent="add"><label>Name<input v-model="form.name" placeholder="python-selenium" required></label><label>Version<input v-model="form.version" placeholder="1.2.3" required></label><label>Image<input v-model="form.image" placeholder="registry.example/runtime:1.2.3" required></label><label>Port<input v-model.number="form.port" type="number" placeholder="8000" required></label><label class="runtime-wide">Description<input v-model="form.description" placeholder="What this runtime executes"></label><div class="runtime-actions"><button class="btn btn-primary" type="submit" :disabled="busy">{{ busy ? 'Saving…' : 'Add runtime' }}</button></div></form></section>
  </div>
</template>
<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { getRuntimes, createRuntime, deleteRuntime } from '../api/catalog'
import type { RuntimeEntry } from '../api/types'
const runtimes = ref<RuntimeEntry[]>([])
const error = ref('')
const busy = ref(false)
const form = reactive({ name: '', version: '', image: '', port: 8000, description: '' })
async function load() { try { runtimes.value = await getRuntimes() } catch (e) { error.value = e instanceof Error ? e.message : String(e) } }
async function add() { busy.value = true; error.value = ''; try { await createRuntime({ ...form }); form.name = ''; form.version = ''; form.image = ''; form.description = ''; await load() } catch (e) { error.value = e instanceof Error ? e.message : String(e) } finally { busy.value = false } }
async function remove(runtime: RuntimeEntry) { if (!window.confirm(`Remove runtime ${runtime.name}@${runtime.version}?`)) return; try { await deleteRuntime(runtime.id); await load() } catch (e) { error.value = e instanceof Error ? e.message : String(e) } }
onMounted(load)
</script>
