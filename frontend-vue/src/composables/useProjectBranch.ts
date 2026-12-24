/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
import { computed, ref, watch, type Ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getBranches } from '../api/catalog'
import type { ProjectBranch } from '../api/types'

export function useProjectBranch(project: Ref<string>) {
  const route = useRoute()
  const router = useRouter()
  const branches = ref<ProjectBranch[]>([])
  const branchId = ref('')
  const loading = ref(false)
  const error = ref('')
  const writable = computed(() => branches.value.find((item) => item.id === branchId.value)?.writable ?? false)
  const current = computed(() => branches.value.find((item) => item.id === branchId.value) || null)
  const readonlyLabel = computed(() => current.value?.kind === 'commit' ? 'read-only (ci-build)' : 'read-only (main)')
  const readonlyMessage = computed(() => current.value?.kind === 'commit' ? 'This CI commit branch is read-only.' : 'The main branch is read-only. Create a branch first.')

  async function load() {
    if (!project.value) { branches.value = []; branchId.value = ''; return }
    loading.value = true
    error.value = ''
    try {
      branches.value = await getBranches(project.value)
      const requested = String(route.query.branchId || '')
      const selected = branches.value.find((item) => item.id === requested)
        || branches.value.find((item) => item.kind === 'main')
        || branches.value[0]
      branchId.value = selected?.id || ''
      if (selected && requested !== selected.id) {
        await router.replace({ path: route.path, query: { ...route.query, projectId: project.value, branchId: selected.id } })
      }
    } catch (cause) {
      error.value = cause instanceof Error ? cause.message : String(cause)
    } finally {
      loading.value = false
    }
  }

  async function select(id: string) {
    if (!id || id === branchId.value) return
    branchId.value = id
    await router.replace({ path: route.path, query: { ...route.query, projectId: project.value, branchId: id } })
  }

  watch(project, load, { immediate: true })
  watch(() => route.query.branchId, async (value) => {
    const id = String(value || '')
    if (!id) return
    if (branches.value.some((item) => item.id === id)) branchId.value = id
    else await load()
  })

  return { branches, branchId, loading, error, writable, readonlyLabel, readonlyMessage, current, load, select }
}
