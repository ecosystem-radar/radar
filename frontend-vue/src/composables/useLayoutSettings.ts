/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
import { ref } from 'vue'
import { getUserSettings, saveLayoutSettings } from '../api/catalog'

export interface LayoutSettings {
  branchPinned: boolean
  sidebarWidth: number
  planPanelHeight: number
  planPanelOpen: boolean
}

const layout = ref<LayoutSettings>({ branchPinned: false, sidebarWidth: 236, planPanelHeight: 340, planPanelOpen: false })
let loaded = false
let loading: Promise<void> | null = null

export function useLayoutSettings() {
  async function load() {
    if (loaded) return
    if (!loading) {
      loading = getUserSettings()
        .then((settings) => {
          layout.value = {
            branchPinned: Boolean(settings.branchPinned),
            sidebarWidth: Number(settings.sidebarWidth) || 236,
            planPanelHeight: Number(settings.planPanelHeight) || 340,
            planPanelOpen: Boolean(settings.planPanelOpen),
          }
          loaded = true
        })
        .catch(() => {})
        .finally(() => { loading = null })
    }
    await loading
  }

  async function update(patch: Partial<LayoutSettings>) {
    Object.assign(layout.value, patch)
    try {
      await saveLayoutSettings(patch)
    } catch {
      // Keep the local layout if the backend is temporarily unavailable.
    }
  }

  return { layout, load, update }
}
