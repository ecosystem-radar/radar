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

(() => {
  'use strict';

  const params = new URLSearchParams(window.location.search);
  const projectName = params.get('project') || '';
  const requestedDraft = params.get('draft') || '';
  const state = {
    project: null,
    drafts: [],
    selected: null,
    features: [],
    ecosystems: [],
    plans: [],
    nameMode: null,
    nameTarget: null,
    applyTarget: null,
  };
  const $ = (id) => document.getElementById(id);

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, (char) => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
    }[char]));
  }

  function basename(path) {
    return String(path || '').split('/').pop() || 'file';
  }

  function projectOf(path) {
    return String(path || '').split('/')[0] || '';
  }

  function api(path, options = {}) {
    return fetch(path, {
      cache: 'no-store',
      headers: { Accept: 'application/json', ...(options.headers || {}) },
      ...options,
    }).then(async (response) => {
      if (!response.ok) {
        const body = await response.text();
        throw new Error(body || `HTTP ${response.status}`);
      }
      return response.status === 204 ? null : response.json();
    });
  }

  function workspace() {
    return state.selected?.folder || projectName;
  }

  function projectKind(project) {
    if (!project) return 'attached project';
    if (project.integrationType === 'built_in') return 'built-in project';
    if (project.integrationType === 'local_simlink') return 'attached · local folder';
    return project.integrationType || 'attached project';
  }

  function projectId() {
    return state.project?.id || null;
  }

  function draftUrl(path) {
    return `/api/projects/${projectId()}/drafts${path}`;
  }

  function editorLink(kind, path) {
    if (!state.selected) return null;
    if (kind === 'ecosystem') {
      return `/ecosystem-edit.html?ecosystem=${encodeURIComponent(path)}&project=${encodeURIComponent(workspace())}`;
    }
    if (kind === 'plan') return `/plan-edit.html?plan=${encodeURIComponent(path)}`;
    return `/feature-edit.html?feature=${encodeURIComponent(path)}`;
  }

  function renderProject() {
    const name = state.project?.projectId || state.project?.name || projectName;
    $('projectName').textContent = name;
    $('projectCrumb').textContent = name;
    $('projectPath').textContent = state.selected
      ? `Draft: ${state.selected.name} · ${state.selected.folder}`
      : state.project?.folderPath || projectName;
    $('projectType').textContent = state.selected ? 'draft copy' : projectKind(state.project);
    document.title = `Radar · ${name}`;
  }

  function renderDrafts() {
    const selected = state.selected;
    $('draftCount').textContent = `${state.drafts.length} draft${state.drafts.length === 1 ? '' : 's'}`;
    $('newDraft').disabled = !projectId();
    $('renameDraft').disabled = !selected;
    $('deleteDraft').disabled = !selected;
    $('applyDraft').disabled = !selected;
    $('draftPreview').textContent = selected
      ? `Editing “${selected.name}” · files save into ${selected.folder}`
      : projectId()
        ? 'Create or select a draft to start editing.'
        : 'Login and attach a project to manage drafts.';

    if (!state.drafts.length) {
      $('draftFiles').innerHTML = '<div class="project-draft-empty">No drafts yet. Create a draft to edit the project without touching its files.</div>';
      return;
    }

    $('draftFiles').innerHTML = state.drafts.map((draft) => `
      <div class="project-draft-file ${selected?.id === draft.id ? 'is-selected' : ''}" data-id="${escapeHtml(draft.id)}">
        <span class="project-draft-kind">DRAFT</span>
        <div class="project-draft-copy">
          <strong>${escapeHtml(draft.name)}</strong>
          <code>${escapeHtml(draft.folder)}</code>
        </div>
        <div class="project-draft-row-actions">
          <button class="btn btn-ghost" type="button" data-action="open" data-id="${escapeHtml(draft.id)}">Open</button>
          <button class="btn btn-ghost" type="button" data-action="rename" data-id="${escapeHtml(draft.id)}">Rename</button>
          <button class="btn btn-ghost" type="button" data-action="delete" data-id="${escapeHtml(draft.id)}">Delete</button>
          <button class="btn btn-primary" type="button" data-action="apply" data-id="${escapeHtml(draft.id)}">Create MR</button>
        </div>
      </div>`).join('');

    $('draftFiles').querySelectorAll('[data-action]').forEach((button) => {
      button.addEventListener('click', () => handleDraftAction(button.dataset.action, button.dataset.id));
    });
  }

  function handleDraftAction(action, id) {
    const draft = state.drafts.find((item) => item.id === id);
    if (!draft) return;
    if (action === 'open') {
      window.location.href = `/project.html?project=${encodeURIComponent(projectName)}&draft=${encodeURIComponent(draft.id)}`;
    } else if (action === 'rename') {
      openNameDialog('rename', draft);
    } else if (action === 'delete') {
      if (window.confirm(`Delete draft “${draft.name}”? The project files are not changed.`)) {
        deleteDraft(draft);
      }
    } else if (action === 'apply') {
      openApplyDialog(draft);
    }
  }

  function renderFeatures() {
    $('featureCount').textContent = String(state.features.length);
    $('projectFeatures').innerHTML = state.features.length
      ? state.features.map((feature) => {
          const link = editorLink('feature', feature);
          const label = feature.slice(workspace().length + 1);
          return link
            ? `<a class="project-item" href="${link}"><span class="project-badge">feature</span><code>${escapeHtml(label)}</code><span>Edit ↗</span></a>`
            : `<div class="project-item"><span class="project-badge">feature</span><code>${escapeHtml(label)}</code><span>Create a draft to edit</span></div>`;
        }).join('')
      : '<div class="project-empty">No features in this project yet.</div>';
  }

  function renderEcosystems() {
    $('ecosystemCount').textContent = String(state.ecosystems.length);
    $('projectEcosystems').innerHTML = state.ecosystems.length
      ? state.ecosystems.map((ecosystem) => {
          const link = editorLink('ecosystem', ecosystem.name);
          return link
            ? `<a class="project-item" href="${link}"><span class="project-badge">ecosystem</span><code>${escapeHtml(ecosystem.name)}</code><span>Edit ↗</span></a>`
            : `<div class="project-item"><span class="project-badge">ecosystem</span><code>${escapeHtml(ecosystem.name)}</code><span>Create a draft to edit</span></div>`;
        }).join('')
      : '<div class="project-empty">No ecosystems in this project yet.</div>';
  }

  function renderPlans() {
    $('planCount').textContent = String(state.plans.length);
    $('projectPlans').innerHTML = state.plans.length
      ? state.plans.map((plan) => {
          const path = plan.path || plan.plan || '';
          const link = editorLink('plan', path);
          const label = plan.displayName || plan.name || basename(path);
          return link
            ? `<a class="project-item" href="${link}"><span class="project-badge">plan</span><code>${escapeHtml(label)}</code><span>Edit ↗</span></a>`
            : `<div class="project-item"><span class="project-badge">plan</span><code>${escapeHtml(label)}</code><span>Create a draft to edit</span></div>`;
        }).join('')
      : '<div class="project-empty">No plans in this project yet.</div>';
  }

  function renderCatalogs() {
    renderFeatures();
    renderEcosystems();
    renderPlans();
  }

  async function loadDrafts() {
    if (!projectId()) {
      state.drafts = [];
      state.selected = null;
      return;
    }
    state.drafts = await api(draftUrl(''));
    state.selected = state.drafts.find((draft) => draft.id === requestedDraft) || null;
  }

  function scoped(feature, workspaceId) {
    return feature && projectOf(feature) === workspaceId;
  }

  async function load() {
    if (!projectName) {
      $('projectError').hidden = false;
      $('projectError').textContent = 'No project selected. Open a project from the Projects page.';
      $('projectName').textContent = 'Project';
      $('newDraft').disabled = true;
      renderDrafts();
      return;
    }

    $('projectName').textContent = projectName;
    $('projectCrumb').textContent = projectName;
    $('projectPath').textContent = projectName;
    document.title = `Radar · ${projectName}`;
    renderDrafts();

    const [projects, features, ecosystems, plans] = await Promise.allSettled([
      api('/api/projects'),
      api('/tests-api/api/feature/features'),
      api('/launcher-api/api/ecosystems'),
      api('/tests-api/api/feature/plan/plans'),
    ]);

    if (projects.status === 'fulfilled') {
      state.project = projects.value.find((project) => (project.projectId || project.name) === projectName) || null;
    }

    try {
      await loadDrafts();
    } catch (error) {
      $('projectError').hidden = false;
      $('projectError').textContent = `Could not load drafts: ${error.message}`;
    }

    const workspaceId = workspace();
    if (features.status === 'fulfilled' && Array.isArray(features.value)) {
      state.features = features.value
        .map((feature) => typeof feature === 'string' ? feature : feature.feature)
        .filter((feature) => scoped(feature, workspaceId));
    }
    if (ecosystems.status === 'fulfilled' && Array.isArray(ecosystems.value)) {
      state.ecosystems = ecosystems.value.filter((ecosystem) => ecosystem.projectId === workspaceId);
    }
    if (plans.status === 'fulfilled' && Array.isArray(plans.value)) {
      state.plans = plans.value.filter((plan) => (plan.projectId || projectOf(plan.path || plan.plan)) === workspaceId);
    }

    renderProject();
    renderDrafts();
    renderCatalogs();

    if (window.location.hash === '#draft') {
      $('draft').scrollIntoView({ block: 'start' });
    }
  }

  function openNameDialog(mode, draft) {
    state.nameMode = mode;
    state.nameTarget = draft || null;
    const isRename = mode === 'rename';
    $('draftNameEyebrow').textContent = isRename ? 'DRAFT / RENAME' : 'DRAFT / NEW';
    $('draftNameTitle').textContent = isRename ? 'Rename draft' : 'New draft';
    $('draftNameCopy').textContent = isRename
      ? 'Change the draft name. The physical draft folder stays the same.'
      : 'Create a physical copy of this project. Edits do not touch the project until you apply the draft.';
    $('draftNameInput').value = isRename ? draft.name : `Draft ${state.drafts.length + 1}`;
    $('draftNameSave').textContent = isRename ? 'Save name' : 'Create draft';
    $('draftNameError').hidden = true;
    $('draftNameDialog').showModal();
  }

  async function saveName() {
    const name = $('draftNameInput').value.trim();
    if (!name) {
      $('draftNameError').hidden = false;
      $('draftNameError').textContent = 'Draft name is required.';
      return;
    }
    const button = $('draftNameSave');
    button.disabled = true;
    try {
      if (state.nameMode === 'rename' && state.nameTarget) {
        await api(draftUrl(`/${state.nameTarget.id}`), {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ name }),
        });
        $('draftNameDialog').close();
        location.reload();
        return;
      }
      const created = await api(draftUrl(''), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name }),
      });
      $('draftNameDialog').close();
      window.location.href = `/project.html?project=${encodeURIComponent(projectName)}&draft=${encodeURIComponent(created.id)}`;
    } catch (error) {
      $('draftNameError').hidden = false;
      $('draftNameError').textContent = `Could not save draft: ${error.message}`;
    } finally {
      button.disabled = false;
    }
  }

  async function deleteDraft(draft) {
    try {
      await api(draftUrl(`/${draft.id}`), { method: 'DELETE' });
      if (state.selected?.id === draft.id) {
        window.location.href = `/project.html?project=${encodeURIComponent(projectName)}`;
      } else {
        location.reload();
      }
    } catch (error) {
      $('projectError').hidden = false;
      $('projectError').textContent = `Could not delete draft: ${error.message}`;
    }
  }

  function openApplyDialog(draft) {
    state.applyTarget = draft;
    $('draftApplyName').textContent = draft.name;
    $('draftApplyError').hidden = true;
    $('draftApplyDialog').showModal();
  }

  async function applyDraft() {
    if (!state.applyTarget) return;
    const button = $('draftApplyConfirm');
    button.disabled = true;
    try {
      await api(draftUrl(`/${state.applyTarget.id}/apply`), { method: 'POST' });
      $('draftApplyDialog').close();
      window.location.href = `/project.html?project=${encodeURIComponent(projectName)}`;
    } catch (error) {
      $('draftApplyError').hidden = false;
      $('draftApplyError').textContent = `Could not apply draft: ${error.message}`;
    } finally {
      button.disabled = false;
    }
  }

  $('newDraft').addEventListener('click', () => openNameDialog('create'));
  $('renameDraft').addEventListener('click', () => state.selected && openNameDialog('rename', state.selected));
  $('deleteDraft').addEventListener('click', () => {
    if (state.selected && window.confirm(`Delete draft “${state.selected.name}”? The project files are not changed.`)) {
      deleteDraft(state.selected);
    }
  });
  $('applyDraft').addEventListener('click', () => state.selected && openApplyDialog(state.selected));
  $('draftNameClose').addEventListener('click', () => $('draftNameDialog').close());
  $('draftNameCancel').addEventListener('click', () => $('draftNameDialog').close());
  $('draftNameSave').addEventListener('click', saveName);
  $('draftApplyClose').addEventListener('click', () => $('draftApplyDialog').close());
  $('draftApplyCancel').addEventListener('click', () => $('draftApplyDialog').close());
  $('draftApplyConfirm').addEventListener('click', applyDraft);
  $('draftNameDialog').addEventListener('click', (event) => {
    if (event.target === $('draftNameDialog')) $('draftNameDialog').close();
  });
  $('draftApplyDialog').addEventListener('click', (event) => {
    if (event.target === $('draftApplyDialog')) $('draftApplyDialog').close();
  });

  load();
})();
