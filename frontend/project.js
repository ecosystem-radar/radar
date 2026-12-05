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
    allFeatures: [],
    allEcosystems: [],
    allPlans: [],
    changes: [],
    nameMode: null,
    nameTarget: null,
    applyTarget: null,
    applyChanges: [],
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

  function relative(path, folder) {
    const prefix = `${folder}/`;
    return String(path || '').startsWith(prefix) ? path.slice(prefix.length) : path.split('/').slice(1).join('/');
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
    const project = encodeURIComponent(projectName);
    const draft = state.selected ? `&draft=${encodeURIComponent(state.selected.id)}` : '';
    if (kind === 'ecosystem') {
      return `/ecosystem-edit.html?ecosystem=${encodeURIComponent(path)}&workspace=${encodeURIComponent(workspace())}&project=${project}${draft}`;
    }
    if (kind === 'plan') return `/plan-edit.html?plan=${encodeURIComponent(path)}&project=${project}${draft}`;
    return `/feature-edit.html?feature=${encodeURIComponent(path)}&project=${project}${draft}`;
  }

  function changePill(status) {
    if (!status) return '';
    const label = status === 'ADDED' ? 'added' : status === 'DELETED' ? 'deleted' : 'modified';
    return `<span class="change-pill is-${label}">${label}</span>`;
  }

  function changeFor(kind, path) {
    return state.changes.find((change) => change.kind === kind && change.path === path) || null;
  }

  function ecosystemChange(name) {
    const prefix = `ecosystems/${name}/`;
    const matches = state.changes.filter((change) => change.path.startsWith(prefix));
    if (!matches.length) return null;
    if (matches.some((change) => change.path === `${prefix}${name}.json` && change.status === 'DELETED')) {
      return 'DELETED';
    }
    if (matches.some((change) => change.status === 'ADDED')) return 'ADDED';
    return 'MODIFIED';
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
    $('draftPreview').textContent = selected
      ? `Editing “${selected.name}” · ${state.changes.length} changed or deleted file${state.changes.length === 1 ? '' : 's'}`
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

  function featureEntries() {
    const entries = new Map();
    state.allFeatures.forEach((feature) => {
      const owner = projectOf(feature);
      if (owner !== projectName && !(state.selected && owner === workspace())) return;
      const rel = relative(feature, owner);
      const current = entries.get(rel);
      if (!current || owner === workspace()) entries.set(rel, { path: feature, owner, rel });
    });
    return [...entries.values()].sort((a, b) => a.rel.localeCompare(b.rel));
  }

  function planEntries() {
    const entries = new Map();
    state.allPlans.forEach((plan) => {
      const full = plan.path || plan.plan || '';
      const owner = plan.projectId || projectOf(full);
      if (owner !== projectName && !(state.selected && owner === workspace())) return;
      const rel = relative(full, owner);
      const current = entries.get(rel);
      if (!current || owner === workspace()) entries.set(rel, { plan, path: full, owner, rel });
    });
    return [...entries.values()].sort((a, b) => a.rel.localeCompare(b.rel));
  }

  function ecosystemEntries() {
    const entries = new Map();
    state.allEcosystems.forEach((ecosystem) => {
      const owner = ecosystem.projectId;
      if (owner !== projectName && !(state.selected && owner === workspace())) return;
      entries.set(ecosystem.name, ecosystem);
    });
    return [...entries.values()].sort((a, b) => a.name.localeCompare(b.name));
  }

  function renderFeatures() {
    const entries = featureEntries();
    $('featureCount').textContent = String(entries.length);
    $('projectFeatures').innerHTML = entries.length
      ? entries.map((entry) => {
          const change = changeFor('feature', `tests/features/${entry.rel}`);
          const link = change?.status === 'DELETED' ? null : editorLink('feature', entry.path);
          const body = `<span class="project-badge">feature</span><code>${escapeHtml(entry.rel)}</code>`;
          return link
            ? `<a class="project-item ${change ? 'is-changed' : ''}" href="${link}">${body}<span class="project-item-end">${changePill(change?.status)}<span>${state.selected ? 'Edit ↗' : 'Open read-only ↗'}</span></span></a>`
            : `<div class="project-item ${change ? 'is-changed' : ''}">${body}<span class="project-item-end">${changePill(change?.status)}<span>${change?.status === 'DELETED' ? 'Deleted' : 'Create a draft to edit'}</span></span></div>`;
        }).join('')
      : '<div class="project-empty">No features in this project yet.</div>';
  }

  function renderEcosystems() {
    const entries = ecosystemEntries();
    $('ecosystemCount').textContent = String(entries.length);
    $('projectEcosystems').innerHTML = entries.length
      ? entries.map((ecosystem) => {
          const status = ecosystemChange(ecosystem.name);
          const link = status === 'DELETED' ? null : editorLink('ecosystem', ecosystem.name);
          const body = `<span class="project-badge">ecosystem</span><code>${escapeHtml(ecosystem.name)}</code>`;
          return link
            ? `<a class="project-item ${status ? 'is-changed' : ''}" href="${link}">${body}<span class="project-item-end">${changePill(status)}<span>${state.selected ? 'Edit ↗' : 'Open read-only ↗'}</span></span></a>`
            : `<div class="project-item ${status ? 'is-changed' : ''}">${body}<span class="project-item-end">${changePill(status)}<span>${status === 'DELETED' ? 'Deleted' : 'Create a draft to edit'}</span></span></div>`;
        }).join('')
      : '<div class="project-empty">No ecosystems in this project yet.</div>';
  }

  function renderPlans() {
    const entries = planEntries();
    $('planCount').textContent = String(entries.length);
    $('projectPlans').innerHTML = entries.length
      ? entries.map((entry) => {
          const change = changeFor('plan', `tests/plans/${entry.rel}`);
          const link = change?.status === 'DELETED' ? null : editorLink('plan', entry.path);
          const label = entry.plan.displayName || entry.plan.name || basename(entry.rel);
          const body = `<span class="project-badge">plan</span><code>${escapeHtml(label)}</code>`;
          const run = `<button class="btn btn-ghost project-run-btn" type="button" data-plan-run="${escapeHtml(entry.path)}" data-plan-label="${escapeHtml(label)}">Run</button>`;
          const open = link ? ` data-plan-open="${escapeHtml(link)}" role="link" tabindex="0"` : '';
          return `<div class="project-item ${change ? 'is-changed' : ''} ${link ? 'is-clickable' : ''}"${open}>${body}<span class="project-item-end">${changePill(change?.status)}${link ? run : `<span>Deleted</span>`}</span></div>`;
        }).join('')
      : '<div class="project-empty">No plans in this project yet.</div>';
    $('projectPlans').querySelectorAll('[data-plan-run]').forEach((button) => {
      button.addEventListener('click', (event) => {
        event.stopPropagation();
        runPlan(button.dataset.planRun, button.dataset.planLabel);
      });
    });
    $('projectPlans').querySelectorAll('[data-plan-open]').forEach((row) => {
      const open = () => { window.location.href = row.dataset.planOpen; };
      row.addEventListener('click', (event) => {
        if (event.target.closest('[data-plan-run]')) return;
        open();
      });
      row.addEventListener('keydown', (event) => {
        if (event.target.closest('[data-plan-run]')) return;
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault();
          open();
        }
      });
    });
  }

  function renderCatalogs() {
    renderFeatures();
    renderEcosystems();
    renderPlans();
  }

  function setRunStatus(text, tone = '') {
    const element = $('projectPlanRun');
    element.hidden = false;
    element.className = `project-plan-run ${tone}`;
    element.textContent = text;
  }

  async function runPlan(path, label) {
    const buttons = [...document.querySelectorAll('[data-plan-run]')];
    buttons.forEach((button) => { button.disabled = true; });
    setRunStatus(`Running “${label}”…`, 'is-running');
    try {
      let run = await api(`/tests-api/api/feature/plan/start?plan=${encodeURIComponent(path)}`, { method: 'POST' });
      const poll = async () => {
        if (run.status !== 'RUNNING') {
          buttons.forEach((button) => { button.disabled = false; });
          setRunStatus(`Plan “${label}” · ${run.status} · ${run.completedFeatures || 0}/${run.totalFeatures || 0}`, run.status === 'PASSED' ? 'is-passed' : 'is-failed');
          return;
        }
        setRunStatus(`Running “${label}” · ${run.completedFeatures || 0}/${run.totalFeatures || 0}`, 'is-running');
        run = await api(`/tests-api/api/feature/plan/runs/${encodeURIComponent(run.id)}`);
        window.setTimeout(poll, 1000);
      };
      await poll();
    } catch (error) {
      buttons.forEach((button) => { button.disabled = false; });
      setRunStatus(`Could not run plan: ${error.message}`, 'is-failed');
    }
  }

  async function loadDrafts() {
    if (!projectId()) {
      state.drafts = [];
      state.selected = null;
      state.changes = [];
      return;
    }
    state.drafts = await api(draftUrl(''));
    state.selected = state.drafts.find((draft) => draft.id === requestedDraft) || null;
    state.changes = state.selected ? await api(draftUrl(`/${state.selected.id}/changes`)) : [];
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
    if (features.status === 'fulfilled' && Array.isArray(features.value)) {
      state.allFeatures = features.value.map((feature) => typeof feature === 'string' ? feature : feature.feature).filter(Boolean);
    }
    if (ecosystems.status === 'fulfilled' && Array.isArray(ecosystems.value)) {
      state.allEcosystems = ecosystems.value;
    }
    if (plans.status === 'fulfilled' && Array.isArray(plans.value)) {
      state.allPlans = plans.value;
    }

    try {
      await loadDrafts();
    } catch (error) {
      $('projectError').hidden = false;
      $('projectError').textContent = `Could not load drafts: ${error.message}`;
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

  async function openApplyDialog(draft) {
    try {
      state.applyTarget = draft;
      state.applyChanges = await api(draftUrl(`/${draft.id}/changes`));
      $('draftApplyName').textContent = draft.name;
      $('draftApplyError').hidden = true;
      $('draftApplyFiles').innerHTML = state.applyChanges.length
        ? state.applyChanges.map((change) => `
            <div class="draft-change-row">
              <span class="change-pill is-${change.status.toLowerCase()}">${change.status.toLowerCase()}</span>
              <code>${escapeHtml(change.path)}</code>
              <span>${escapeHtml(change.kind)}</span>
            </div>`).join('')
        : '<div class="draft-change-empty">No file changes in this draft.</div>';
      $('draftApplyConfirm').disabled = state.applyChanges.length === 0;
      $('draftApplyDialog').showModal();
    } catch (error) {
      $('projectError').hidden = false;
      $('projectError').textContent = `Could not read draft changes: ${error.message}`;
    }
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
