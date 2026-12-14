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
  <div v-if="!auth.loaded" class="auth-gate">
    <div class="auth-gate-card auth-loading">Loading…</div>
  </div>
  <div v-else-if="!auth.session?.authenticated" class="auth-gate">
    <form class="auth-gate-card" novalidate @submit.prevent="submit">
      <div class="auth-gate-head">
        <div class="eyebrow">RADAR ACCOUNT</div>
        <h2>{{ auth.session?.needsRegistration ? 'Create your organization' : 'Login' }}</h2>
        <p v-if="auth.session?.needsRegistration">Set up the first account for this Radar instance.</p>
      </div>
      <div class="auth-fields">
        <div v-if="auth.session?.needsRegistration" class="auth-field auth-org-field">
          <label for="auth-organization">Organization name</label>
          <input id="auth-organization" v-model="organization" autocomplete="organization" required
                 :aria-invalid="Boolean(errors.organization)" :class="{ 'is-invalid': errors.organization }"
                 @input="clearError('organization')">
          <small v-if="errors.organization" class="auth-field-error">{{ errors.organization }}</small>
        </div>
        <div v-if="auth.session?.needsRegistration" class="auth-field">
          <label for="auth-name">Your name</label>
          <input id="auth-name" v-model="name" autocomplete="name" required
                 :aria-invalid="Boolean(errors.name)" :class="{ 'is-invalid': errors.name }"
                 @input="clearError('name')">
          <small v-if="errors.name" class="auth-field-error">{{ errors.name }}</small>
        </div>
        <div class="auth-field">
          <label for="auth-email">Email</label>
          <input id="auth-email" v-model="email" type="email" autocomplete="email" required
                 :aria-invalid="Boolean(errors.email)" :class="{ 'is-invalid': errors.email }"
                 @input="clearError('email')">
          <small v-if="errors.email" class="auth-field-error">{{ errors.email }}</small>
        </div>
      </div>
      <div v-if="error" class="page-error">{{ error }}</div>
      <button class="btn btn-primary auth-submit" type="submit" :disabled="busy">
        {{ busy ? '…' : 'Continue' }}
      </button>
    </form>
  </div>
  <slot v-else />
</template>
<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { auth, loadAuth, login, register } from '../api/auth'

const organization = ref('')
const name = ref('')
const email = ref('')
const error = ref('')
const busy = ref(false)
const errors = reactive({ organization: '', name: '', email: '' })
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
onMounted(loadAuth)

function clearError(field: keyof typeof errors) {
  errors[field] = ''
  error.value = ''
}

function validate() {
  errors.organization = ''
  errors.name = ''
  errors.email = ''
  if (auth.session?.needsRegistration) {
    if (!organization.value.trim()) errors.organization = 'Organization name is required.'
    if (!name.value.trim()) errors.name = 'Your name is required.'
  }
  if (!email.value.trim()) errors.email = 'Email is required.'
  else if (!EMAIL.test(email.value.trim())) errors.email = 'Enter a valid email address.'
  return !errors.organization && !errors.name && !errors.email
}

async function submit() {
  error.value = ''
  if (!validate()) return
  busy.value = true
  try {
    if (auth.session?.needsRegistration) {
      await register(organization.value.trim(), name.value.trim(), email.value.trim())
    } else {
      await login(email.value.trim())
    }
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : String(cause)
  } finally {
    busy.value = false
  }
}
</script>
