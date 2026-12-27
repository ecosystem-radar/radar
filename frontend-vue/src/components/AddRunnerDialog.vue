<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
  Licensed under the Apache License, Version 2.0
-->
<template>
  <dialog ref="dialog" class="runner-dialog" @close="reset">
    <div class="runner-dialog-head">
      <div><div class="eyebrow">RUNNER</div><h2>{{ created ? 'Runner created' : 'Add runner' }}</h2></div>
      <button class="icon-button runner-dialog-close" type="button" aria-label="Close" @click="close"><AppIcon name="x" /></button>
    </div>
    <div v-if="!created" class="vue-dialog-body">
      <p class="settings-copy">Radar generates a unique runner id. Start the runner with the command shown after it is created.</p>
      <form class="vue-form" @submit.prevent="create">
        <label>Runner name<input v-model="name" required maxlength="255" placeholder="local-runner"></label>
        <label>Type<select v-model="type"><option value="docker-mac">Docker · macOS</option><option value="docker-windows">Docker · Windows</option><option value="kubernetes">Kubernetes</option></select></label>
        <div v-if="error" class="page-error">{{ error }}</div>
        <div class="vue-dialog-actions"><button class="btn btn-ghost" type="button" @click="close">Cancel</button><button class="btn btn-primary" type="submit" :disabled="busy">{{ busy ? 'Creating…' : 'Add runner' }}</button></div>
      </form>
    </div>
    <div v-else class="vue-dialog-body">
      <p class="settings-copy">Runner <code>{{ created.id }}</code> is waiting for a connection. Start it with this command:</p>
      <div class="cicd-console"><div class="cicd-console-bar"><span>START RUNNER</span><button class="cicd-copy" type="button" @click="copyCommand">{{ copied ? 'copied' : 'copy' }}</button></div><pre><span class="cicd-console-prompt">&gt; </span>{{ command }}</pre></div>
      <div class="vue-dialog-actions"><button class="btn btn-primary" type="button" @click="copyCommand">{{ copied ? 'Copied' : 'Copy command' }}</button><button class="btn btn-ghost" type="button" @click="close">Done</button></div>
    </div>
  </dialog>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { api, jsonRequest } from '../api/client'
import { runnerCommand } from '../api/runners'
import type { Runner } from '../api/types'
import AppIcon from './AppIcon.vue'
const emit = defineEmits<{ created: [runner: Runner] }>()
const dialog = ref<HTMLDialogElement | null>(null)
const name = ref('local-runner')
const type = ref('docker-mac')
const busy = ref(false)
const error = ref('')
const created = ref<Runner | null>(null)
const copied = ref(false)
const command = computed(() => created.value ? runnerCommand(created.value) : '')
function show() { name.value = 'local-runner'; type.value = 'docker-mac'; error.value = ''; copied.value = false; dialog.value?.showModal() }
function close() { dialog.value?.close() }
function reset() { created.value = null; error.value = ''; busy.value = false; copied.value = false }
async function create() {
  if (!name.value.trim()) { error.value = 'Runner name is required.'; return }
  busy.value = true; error.value = ''
  try {
    created.value = await api<Runner>('/api/runners', jsonRequest({ name: name.value.trim(), type: type.value }))
    emit('created', created.value)
  } catch (cause) { error.value = cause instanceof Error ? cause.message : String(cause) }
  finally { busy.value = false }
}
async function copyCommand() {
  if (!command.value) return
  try { await navigator.clipboard.writeText(command.value); copied.value = true; window.setTimeout(() => { copied.value = false }, 1600) } catch { /* clipboard unavailable */ }
}
defineExpose({ show })
</script>
