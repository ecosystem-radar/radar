/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import { reactive } from 'vue'
import { api, jsonRequest } from './client'

export interface Session {
  authenticated: boolean
  userName?: string
  defaultProject?: string | null
  needsRegistration?: boolean
}

export const auth = reactive<{ session: Session | null; loaded: boolean }>({ session: null, loaded: false })

export async function loadAuth() {
  try {
    auth.session = await api<Session>('/api/auth/status')
  } catch {
    auth.session = null
  } finally {
    auth.loaded = true
  }
}

export async function login(email: string) {
  await api('/api/auth/login', jsonRequest({ email }))
  await loadAuth()
}

export async function register(organizationName: string, name: string, email: string) {
  await api('/api/auth/register', jsonRequest({ organizationName, name, email }))
  await loadAuth()
}

export async function logout() {
  await api('/api/auth/logout', { method: 'POST' })
  auth.session = null
}
