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
  <div class="topbar-auth">
    <template v-if="auth.session?.authenticated">
      <RouterLink class="auth-default" to="/settings">Default: {{ auth.session.defaultProject || 'All projects' }}</RouterLink>
      <RouterLink class="auth-user" to="/settings"><span class="auth-dot"></span>{{ auth.session.userName }}</RouterLink>
    </template>
    <button v-else-if="auth.loaded" class="btn btn-ghost auth-login" type="button" @click="dialog?.showModal()">Login</button>
  </div>
  <dialog ref="dialog" class="vue-dialog">
    <form @submit.prevent="submit">
      <div class="vue-dialog-head"><div><div class="eyebrow">RADAR ACCOUNT</div><h2>{{ auth.session?.needsRegistration ? 'Create your organization' : 'Login' }}</h2></div><button class="icon-button" type="button" @click="dialog?.close()"><AppIcon name="x" /></button></div>
      <div class="vue-dialog-body">
        <div v-if="auth.session?.needsRegistration" class="vue-form" style="padding:0 0 12px">
          <label>Organization name<input v-model="organization" autocomplete="organization"></label>
          <label>Your name<input v-model="name" autocomplete="name"></label>
        </div>
        <div class="vue-form" style="padding:0">
          <label>Email<input v-model="email" type="email" autocomplete="email"></label>
        </div>
        <div v-if="error" class="page-error">{{ error }}</div>
        <div class="vue-dialog-actions"><button class="btn btn-ghost" type="button" @click="dialog?.close()">Cancel</button><button class="btn btn-primary" type="submit" :disabled="busy">{{ busy ? '…' : 'Continue' }}</button></div>
      </div>
    </form>
  </dialog>
</template>
<script setup lang="ts">
import { ref } from 'vue'
import AppIcon from './AppIcon.vue'
import { auth, login, register } from '../api/auth'
const dialog = ref<HTMLDialogElement | null>(null)
const email = ref('')
const name = ref('')
const organization = ref('')
const error = ref('')
const busy = ref(false)
async function submit() {
  busy.value = true; error.value = ''
  try {
    if (auth.session?.needsRegistration) await register(organization.value, name.value, email.value)
    else await login(email.value)
    dialog.value?.close()
  } catch (e) { error.value = e instanceof Error ? e.message : String(e) }
  finally { busy.value = false }
}
</script>
