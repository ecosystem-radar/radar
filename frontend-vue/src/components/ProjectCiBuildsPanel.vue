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
  <section class="panel project-ci-builds-panel">
    <div class="project-ci-builds-head">
      <div>
        <div class="eyebrow">CI</div>
        <h2>CI builds</h2>
      </div>
      <span class="soft-pill">{{ ciBranches.length }} retained</span>
    </div>
    <p class="project-ci-builds-copy">Temporary read-only commit branches. Successful and failed builds stay here for 2 days.</p>
    <div v-if="!ciBranches.length" class="project-ci-builds-empty">No retained CI builds.</div>
    <div v-else class="project-ci-builds-table" role="table" aria-label="CI builds">
      <div class="project-ci-builds-row project-ci-builds-cols" role="row">
        <span role="columnheader">Branch</span>
        <span role="columnheader">Commit</span>
        <span role="columnheader">Message</span>
        <span role="columnheader">Status</span>
        <span role="columnheader" class="project-ci-builds-mr-head">MR</span>
        <span role="columnheader">Last run</span>
        <span role="columnheader">Age</span>
        <span role="columnheader">Duration</span>
        <span role="columnheader" class="project-ci-builds-delete-head" aria-label="Delete"></span>
      </div>
      <div v-for="branch in ciBranches" :key="branch.id" class="project-ci-builds-row" role="row" tabindex="0" @click="$emit('open', branch)" @keydown.enter.self="$emit('open', branch)" @keydown.space.self.prevent="$emit('open', branch)">
        <span class="project-ci-builds-branch" role="cell" :title="branch.sourceBranch || branch.name">
          <strong>{{ branch.sourceBranch || branch.name || 'n/a' }}</strong>
        </span>
        <span class="project-ci-builds-commit" role="cell" :title="branch.commitId || ''">
          <strong>{{ shortCommit(branch.commitId) || 'n/a' }}</strong>
        </span>
        <span class="project-ci-builds-message" role="cell" :title="branch.commitMessage || ''">
          {{ branch.commitMessage || 'n/a' }}
        </span>
        <span class="project-ci-builds-status" role="cell">
          <span v-if="branch.buildStatus" class="ci-build-status" :class="'is-' + branch.buildStatus.toLowerCase()">{{ branch.buildStatus }}</span>
          <span v-else>n/a</span>
        </span>
        <span class="project-ci-builds-mr-cell" role="cell">
          <a v-if="branch.mergeRequestUrl" class="project-ci-builds-mr" :href="branch.mergeRequestUrl" target="_blank" rel="noopener" @click.stop @keydown.stop>{{ mergeRequestLabel(branch) || 'MR' }}</a>
          <span v-else>{{ mergeRequestLabel(branch) || 'n/a' }}</span>
        </span>
        <span class="project-ci-builds-run" role="cell">{{ formatRunTime(branch.buildStartedAt) }}</span>
        <span class="project-ci-builds-age" role="cell">{{ formatAge(branch.createdAt) }}</span>
        <span class="project-ci-builds-duration" role="cell">{{ formatDuration(branch.buildStartedAt, branch.buildFinishedAt) }}</span>
        <span class="project-ci-builds-delete" role="cell">
          <button class="icon-button project-ci-build-delete" type="button" title="Delete CI build" aria-label="Delete CI build" @click.stop="askDelete(branch)" @keydown.stop><AppIcon name="x" :size="12" /></button>
        </span>
      </div>
    </div>
    <dialog ref="deleteDialog" class="create-dialog confirm-dialog">
      <div class="create-dialog-body">
        <div class="create-dialog-head">
          <div><div class="eyebrow">CI build</div><h2>delete commit branch?</h2></div>
          <button class="icon-button" type="button" @click="cancelDelete"><AppIcon name="x" /></button>
        </div>
        <p class="confirm-copy">Delete <code>{{ pendingDelete?.name }}</code> and its plan runs? The branch worktree is removed too.</p>
        <div v-if="deleteError" class="page-error">{{ deleteError }}</div>
        <div class="create-actions">
          <button class="btn btn-ghost" type="button" :disabled="deleteBusy" @click="cancelDelete">cancel</button>
          <button class="btn btn-danger" type="button" :disabled="deleteBusy" @click="confirmDelete">{{ deleteBusy ? 'deleting…' : 'delete' }}</button>
        </div>
      </div>
    </dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import AppIcon from './AppIcon.vue'
import type { ProjectBranch } from '../api/types'
import { mergeRequestLabel } from '../api/display'
import { deleteBranch } from '../api/catalog'

const props = defineProps<{ projectId: string; branches: ProjectBranch[] }>()
const emit = defineEmits<{ open: [branch: ProjectBranch]; deleted: [branchId: string] }>()
const deleteDialog = ref<HTMLDialogElement | null>(null)
const pendingDelete = ref<ProjectBranch | null>(null)
const deleteError = ref('')
const deleteBusy = ref(false)

const ciBranches = computed(() => props.branches
  .filter((branch) => branch.kind === 'commit')
  .slice()
  .sort((a, b) => new Date(b.createdAt || 0).getTime() - new Date(a.createdAt || 0).getTime()))

function shortCommit(value?: string | null) {
  return value ? value.slice(0, 7) : ''
}

function formatRunTime(value?: string | null) {
  return value ? new Date(value).toLocaleString() : 'n/a'
}

function formatAge(value?: string | null) {
  if (!value) return 'n/a'
  const minutes = Math.max(0, Math.floor((Date.now() - new Date(value).getTime()) / 60000))
  if (minutes < 60) return `${minutes}m`
  const hours = Math.floor(minutes / 60)
  if (hours < 48) return `${hours}h`
  return `${Math.floor(hours / 24)}d`
}

function formatDuration(start?: string | null, finish?: string | null) {
  if (!start || !finish) return 'n/a'
  const seconds = Math.max(0, Math.round((new Date(finish).getTime() - new Date(start).getTime()) / 1000))
  if (seconds < 60) return `${seconds}s`
  const minutes = Math.floor(seconds / 60)
  if (minutes < 60) return `${minutes}m ${seconds % 60}s`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours}h ${minutes % 60}m`
  return `${Math.floor(hours / 24)}d ${hours % 24}h`
}

function askDelete(branch: ProjectBranch) {
  pendingDelete.value = branch
  deleteError.value = ''
  void nextTick(() => deleteDialog.value?.showModal())
}

function cancelDelete() {
  deleteDialog.value?.close()
  pendingDelete.value = null
  deleteError.value = ''
}

async function confirmDelete() {
  const branch = pendingDelete.value
  if (!branch) return
  deleteBusy.value = true
  deleteError.value = ''
  try {
    await deleteBranch(props.projectId, branch.id)
    deleteDialog.value?.close()
    pendingDelete.value = null
    emit('deleted', branch.id)
  } catch (error) {
    deleteError.value = error instanceof Error ? error.message : String(error)
  } finally {
    deleteBusy.value = false
  }
}
</script>
