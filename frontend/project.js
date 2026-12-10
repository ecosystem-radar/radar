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
    planRuns: [],
    expandedPlanRuns: new Set(),
    expandedPlanFeatures: new Set(),
    expandedPlanScenarios: new Set(),
    seenPlanRuns: new Set(),
    planPollTimer: null,
    createKind: null,
    pointerX: 0,
    pointerY: 0,
    checkoutTimer: null,
  };
  const $ = (id) => document.getElementById(id);

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, (char) => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
    }[char]));
  }

  function progress(completed, total) {
    const done = Number(completed) || 0;
    const all = Number(total) || 0;
    return all ? Math.min(100, Math.round((done / all) * 100)) : 0;
  }

  function shortPath(path, max = 52) {
    const value = String(path || '');
    if (value.length <= max) return value;
    const tail = value.slice(-max);
    const slash = tail.indexOf('/');
    return `...${slash >= 0 ? tail.slice(slash) : tail}`;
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

  function renderProjectTree() {
    const tree = $('projectTree');
    if (!tree || !state.project) return;
    tree.hidden = false;
    const current = $('projectTreeCurrent');
    current.textContent = state.project.name || projectName;
    current.classList.add('is-current');
    current.href = `/project.html?project=${encodeURIComponent(projectName)}`;
    $('projectTreeSettings').href = `/project-settings.html?project=${encodeURIComponent(projectName)}`;
    if ($('projectTreeCicd')) $('projectTreeCicd').href = `/project-cicd.html?project=${encodeURIComponent(projectName || state.project?.name || '')}`;
  }

  function checkoutLabel(settings) {
    if (settings.checkoutState === 'CHECKING_OUT') return 'Checking out the Git project…';
    if (settings.checkoutState === 'FAILED') return settings.checkoutError || 'Git checkout failed.';
    return '';
  }

  function renderCheckout(settings) {
    const banner = $('projectCheckout');
    if (!banner) return;
    const label = checkoutLabel(settings);
    banner.hidden = !label;
    banner.classList.toggle('is-failed', settings.checkoutState === 'FAILED');
    banner.innerHTML = settings.checkoutState === 'CHECKING_OUT'
      ? `<span class="project-checkout-spinner"></span><span>${escapeHtml(label)}</span>`
      : label ? `<span>${escapeHtml(label)}</span>` : '';
  }

  async function pollCheckout() {
    if (!state.project || state.project.integrationType !== 'git' || state.selected) return;
    try {
      const settings = await api(`/api/projects/${state.project.id}/settings`);
      renderCheckout(settings);
      if (settings.checkoutState === 'CHECKING_OUT') {
        state.checkoutTimer = window.setTimeout(pollCheckout, 1000);
      }
    } catch (error) {
      renderCheckout({ checkoutState: 'FAILED', checkoutError: error.message });
    }
  }

  async function triggerCheckout() {
    if (!state.project || state.project.integrationType !== 'git' || state.selected) return;
    try {
      const current = await api(`/api/projects/${state.project.id}/settings`);
      if (current.hasWebhookSecret) {
        renderCheckout(current);
        if (current.checkoutState === 'CHECKING_OUT') state.checkoutTimer = window.setTimeout(pollCheckout, 1000);
        return;
      }
      const settings = await api(`/api/projects/${state.project.id}/checkout`, { method: 'POST' });
      renderCheckout(settings);
      if (settings.checkoutState === 'CHECKING_OUT') {
        state.checkoutTimer = window.setTimeout(pollCheckout, 1000);
      }
    } catch (error) {
      renderCheckout({ checkoutState: 'FAILED', checkoutError: error.message });
    }
  }

  function renderProject() {
    const name = state.project?.projectId || state.project?.name || projectName;
    $('projectName').textContent = name;
    $('projectCrumb').textContent = name;
    $('projectPath').textContent = state.selected
      ? `Draft: ${state.selected.name}`
      : state.project?.folderPath || projectName;
    $('projectType').textContent = state.selected ? 'draft copy' : projectKind(state.project);
    document.title = `Radar · ${name}`;
    renderProjectTree();
  }

  function renderDrafts() {
    renderCreateButtons();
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

    $('draftFiles').innerHTML = state.drafts.map((draft) => {
      const open = selected?.id === draft.id;
      return `
      <div class="project-draft-file ${open ? 'is-selected' : ''}" data-id="${escapeHtml(draft.id)}">
        <span class="draft-open-slot">${open ? `<button class="draft-open-btn" type="button" data-action="open-menu" data-id="${escapeHtml(draft.id)}" title="Open draft" aria-label="Open draft" aria-haspopup="menu"><svg class="icon draft-open-icon"><use href="#i-eye"/></svg></button>` : ''}</span>
        <div class="project-draft-copy">
          <div class="draft-name-line">
            <strong>${escapeHtml(draft.name)}</strong>
            <button class="draft-icon-btn" type="button" data-action="rename" data-id="${escapeHtml(draft.id)}" title="Rename draft" aria-label="Rename draft"><svg class="icon"><use href="#i-pencil"/></svg></button>
            <button class="draft-icon-btn draft-remove-btn" type="button" data-action="delete" data-id="${escapeHtml(draft.id)}" title="Remove draft" aria-label="Remove draft"><svg class="icon"><use href="#i-x"/></svg></button>
          </div>
        </div>
        <div class="project-draft-row-actions">
          ${open ? '' : `<button class="btn btn-ghost" type="button" data-action="open" data-id="${escapeHtml(draft.id)}">Open</button>`}
          ${open ? `<button class="btn btn-primary" type="button" data-action="apply" data-id="${escapeHtml(draft.id)}">Create MR</button>` : ''}
        </div>
      </div>`;
    }).join('');

    $('draftFiles').querySelectorAll('[data-action]').forEach((button) => {
      if (button.dataset.action === 'open-menu') return;
      button.addEventListener('click', () => handleDraftAction(button.dataset.action, button.dataset.id));
    });
    $('draftFiles').querySelectorAll('[data-action="open-menu"]').forEach((button) => {
      button.addEventListener('click', (event) => {
        event.stopPropagation();
        openDraftMenu(button, event);
      });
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
    state.allFeatures.forEach((item) => {
      const feature = item.feature;
      const owner = projectOf(feature);
      if (owner !== projectName && !(state.selected && owner === workspace())) return;
      const rel = relative(feature, owner);
      const current = entries.get(rel);
      const name = item.name || basename(rel).replace(/\.[^.]+$/, '');
      if (!current || owner === workspace()) entries.set(rel, { path: feature, owner, rel, name, steps: item.steps || 0 });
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
    $('projectFeatures').innerHTML = entries.length
      ? entries.map((entry) => {
          const change = changeFor('feature', `tests/features/${entry.rel}`);
          const link = change?.status === 'DELETED' ? null : editorLink('feature', entry.path);
          const body = `<strong class="project-feature-name">${escapeHtml(entry.name)}</strong><span class="project-badge">steps: ${entry.steps || 0}</span>`;
          const path = `<code class="project-item-path" title="${escapeHtml(`${projectName}/tests/features/${entry.rel}`)}">${escapeHtml(shortPath(`${projectName}/tests/features/${entry.rel}`))}</code>`;
          return link
            ? `<a class="project-item ${change ? 'is-changed' : ''}" href="${link}">${body}<span class="project-item-end">${changePill(change?.status)}${path}</span></a>`
            : `<div class="project-item ${change ? 'is-changed' : ''}">${body}<span class="project-item-end">${changePill(change?.status)}${path}</span></div>`;
        }).join('')
      : '<div class="project-empty">No features in this project yet.</div>';
  }

  function renderEcosystems() {
    const entries = ecosystemEntries();
    $('projectEcosystems').innerHTML = entries.length
      ? entries.map((ecosystem) => {
          const status = ecosystemChange(ecosystem.name);
          const link = status === 'DELETED' ? null : editorLink('ecosystem', ecosystem.name);
          const units = Object.values(ecosystem.tags || {}).reduce((total, value) => total + (Number(value) || 0), 0);
          const body = `<strong class="project-feature-name">${escapeHtml(ecosystem.name)}</strong><span class="project-badge">units: ${units}</span>`;
          const path = `<code class="project-item-path" title="${escapeHtml(`${projectName}/ecosystems/${ecosystem.name}/${ecosystem.name}.json`)}">${escapeHtml(shortPath(`${projectName}/ecosystems/${ecosystem.name}/${ecosystem.name}.json`))}</code>`;
          return link
            ? `<a class="project-item ${status ? 'is-changed' : ''}" href="${link}">${body}<span class="project-item-end">${changePill(status)}${path}</span></a>`
            : `<div class="project-item ${status ? 'is-changed' : ''}">${body}<span class="project-item-end">${changePill(status)}${path}</span></div>`;
        }).join('')
      : '<div class="project-empty">No ecosystems in this project yet.</div>';
  }

  function planStepList(steps) {
    if (!steps?.length) return '<div class="control-expand-empty">No steps reported yet.</div>';
    return `<div class="control-step-list">${steps.map((step) => {
      const status = step.status || 'NOT_RUN';
      return `<div class="control-step is-${status.toLowerCase()}">
        <span class="control-step-dot"></span>
        <code>${escapeHtml([step.keyword, step.text].filter(Boolean).join(' '))}</code>
        <span class="control-step-status">${status === 'NOT_RUN' ? 'not run' : status.toLowerCase()}</span>
        ${step.error ? `<span class="control-step-error">${escapeHtml(step.error)}</span>` : ''}
      </div>`;
    }).join('')}</div>`;
  }

  function planScenarioError(scenario, feature) {
    const errors = (scenario.steps || []).filter((step) => step.error);
    if (!errors.length) {
      if (scenario.status === 'FAILED') return '<div class="control-scenario-error">Scenario failed without a step error.</div>';
      if (feature.error) return `<div class="control-scenario-error">${escapeHtml(feature.error)}</div>`;
      return '';
    }
    return `<div class="control-scenario-error">${errors.map((step) => `
      <div><strong>${escapeHtml([step.keyword, step.text].filter(Boolean).join(' '))}</strong><span>${escapeHtml(step.error)}</span></div>`).join('')}</div>`;
  }

  function planScenarioList(run, feature, featureIndex) {
    const scenarios = feature.featureResult?.scenarios || [];
    if (!scenarios.length) return '<div class="control-expand-empty">No scenarios reported yet.</div>';
    return `<div class="control-scenario-list">${scenarios.map((scenario, scenarioIndex) => {
      const status = scenario.status || 'NOT_RUN';
      const key = `${run.id}:${featureIndex}:${scenarioIndex}`;
      const open = state.expandedPlanScenarios.has(key);
      return `<div class="control-scenario is-${status.toLowerCase()} ${open ? 'is-open' : ''}"
                   data-plan-scenario-index="${scenarioIndex}" data-plan-feature-index="${featureIndex}">
        <div class="control-scenario-head">
          <span class="control-scenario-dot"></span>
          <strong>${escapeHtml(scenario.name || 'Scenario')}</strong>
          <span class="control-scenario-status">${status.toLowerCase()}</span>
          <span class="control-scenario-arrow">${open ? '−' : '+'}</span>
        </div>
        ${open ? `<div class="control-scenario-detail">${planStepList(scenario.steps)}${planScenarioError(scenario, feature)}</div>` : ''}
      </div>`;
    }).join('')}</div>`;
  }

  function planFeatureStatusRows(run) {
    const features = run.featureStatuses || run.features || [];
    if (!features.length) return '<div class="control-expand-empty">No features reported yet.</div>';
    return `<div class="control-feature-status-list">${features.map((feature, index) => {
      const status = feature.status || 'NOT_RUN';
      const key = `${run.id}:${index}`;
      const open = state.expandedPlanFeatures.has(key);
      const canOpen = Boolean(feature.featureResult) || Boolean(feature.error);
      return `<div class="control-feature-status is-${status.toLowerCase()} ${canOpen ? 'is-clickable' : ''} ${open ? 'is-open' : ''}"
                   data-plan-feature-index="${index}">
        <div class="control-feature-status-head">
          <span class="control-feature-status-dot"></span>
          <span class="control-feature-status-name">${escapeHtml(feature.feature)}</span>
          <span class="control-feature-status-eco">${escapeHtml(feature.ecosystem || '')}</span>
          <span class="control-feature-status-label">${status === 'NOT_RUN' ? 'not run' : status.toLowerCase()}</span>
          ${canOpen ? `<span class="control-feature-status-arrow">${open ? '−' : '+'}</span>` : ''}
        </div>
        ${open ? `<div class="control-feature-detail">
          ${feature.error
            ? `<div class="control-scenario-error">${escapeHtml(feature.error)}</div>`
            : planScenarioList(run, feature, index)}
        </div>` : ''}
      </div>`;
    }).join('')}</div>`;
  }

  function planExpansion(run) {
    const pct = progress(run.completedFeatures, run.totalFeatures);
    return `<div class="control-expansion project-plan-expansion" data-plan-expansion-run="${escapeHtml(run.id)}">
      <div class="control-expand-head">
        <div><span class="eyebrow">CURRENT FEATURE</span><strong>${escapeHtml(run.currentFeature || 'Waiting for next feature')}</strong></div>
        <div class="control-expand-progress"><span>${pct}%</span><div class="progress-track"><div class="progress-fill" style="width:${pct}%"></div></div></div>
      </div>
      <div class="control-expand-subhead">All plan features</div>
      ${planFeatureStatusRows(run)}
    </div>`;
  }

  function planRunFor(path) {
    return state.planRuns
      .filter((run) => run.planPath === path)
      .sort((a, b) => String(b.startedAt || '').localeCompare(String(a.startedAt || '')))[0] || null;
  }

  function renderPlans() {
    const entries = planEntries();
    $('projectPlans').innerHTML = entries.length
      ? entries.map((entry) => {
          const change = changeFor('plan', `tests/plans/${entry.rel}`);
          const link = change?.status === 'DELETED' ? null : editorLink('plan', entry.path);
          const label = entry.plan.displayName || entry.plan.name || basename(entry.rel);
          const run = planRunFor(entry.path);
          const active = Boolean(run);
          const expanded = active && state.expandedPlanRuns.has(run.id);
          const features = Array.isArray(entry.plan.features) ? entry.plan.features.length : 0;
          const body = `<code class="project-plan-name">${escapeHtml(label)}</code><span class="project-badge">features: ${features}</span>`;
          const planPath = `<code class="project-item-path" title="${escapeHtml(`${projectName}/tests/plans/${entry.rel}`)}">${escapeHtml(shortPath(`${projectName}/tests/plans/${entry.rel}`))}</code>`;
          const runButton = active
            ? '<span class="project-run-active">Running</span>'
            : `<button class="project-run-btn project-run-play" type="button" data-plan-run="${escapeHtml(entry.path)}" data-plan-label="${escapeHtml(label)}" title="Run plan" aria-label="Run plan"><svg class="icon"><use href="#i-play"/></svg></button>`;
          const attrs = active
            ? ` data-plan-expand="${escapeHtml(run.id)}" role="link" tabindex="0"`
            : (link ? ` data-plan-open="${escapeHtml(link)}" role="link" tabindex="0"` : '');
          return `<div class="project-item ${change ? 'is-changed' : ''} ${link ? 'is-clickable' : ''} ${active ? 'is-running-plan' : ''}"${attrs}>${body}<span class="project-item-end">${changePill(change?.status)}${planPath}${link || active ? runButton : '<span>Deleted</span>'}</span></div>`
            + (expanded ? planExpansion(run) : '');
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
    $('projectPlans').querySelectorAll('[data-plan-expand]').forEach((row) => {
      const toggle = (event) => {
        if (event.target.closest('[data-plan-run]')) return;
        if (state.expandedPlanRuns.has(row.dataset.planExpand)) state.expandedPlanRuns.delete(row.dataset.planExpand);
        else state.expandedPlanRuns.add(row.dataset.planExpand);
        renderPlans();
      };
      row.addEventListener('click', toggle);
      row.addEventListener('keydown', (event) => {
        if (event.target.closest('[data-plan-run]')) return;
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault();
          toggle(event);
        }
      });
    });
  }

  function loadPlanRuns() {
    return api('/tests-api/api/feature/plan/runs')
      .then((runs) => {
        state.planRuns = Array.isArray(runs) ? runs : [];
        state.planRuns.forEach((run) => {
          if (!state.seenPlanRuns.has(run.id)) {
            state.seenPlanRuns.add(run.id);
            state.expandedPlanRuns.add(run.id);
          }
        });
        const status = $('projectPlanRun');
        if (status) status.hidden = state.planRuns.length === 0;
        renderPlans();
      })
      .catch(() => {
        state.planRuns = [];
        renderPlans();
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
    setRunStatus(`Starting “${label}”…`, 'is-running');
    try {
      await api(`/tests-api/api/feature/plan/start?plan=${encodeURIComponent(path)}`, { method: 'POST' });
      await loadPlanRuns();
      const run = planRunFor(path);
      if (run) state.expandedPlanRuns.add(run.id);
      renderPlans();
      setRunStatus(`Running “${label}” · expand the plan row for progress.`, 'is-running');
    } catch (error) {
      setRunStatus(`Could not run plan: ${error.message}`, 'is-failed');
    }
  }

  function openDraftMenu(button, event) {
    const menu = $('draftContextMenu');
    if (!menu) return;
    if (!menu.hidden) {
      menu.hidden = true;
      button.setAttribute('aria-expanded', 'false');
      return;
    }
    menu.hidden = false;
    const rect = button.getBoundingClientRect();
    const x = event && event.clientX !== 0 ? event.clientX : (state.pointerX || rect.left);
    const y = event && event.clientY !== 0 ? event.clientY : (state.pointerY || rect.top);
    // The app shell is scaled with CSS zoom; fixed coordinates are multiplied by it.
    const zoom = Number.parseFloat(getComputedStyle(document.body).zoom) || 1;
    const menuWidth = menu.offsetWidth * zoom;
    const menuHeight = menu.offsetHeight * zoom;
    const left = Math.max(8, Math.min(x, window.innerWidth - menuWidth - 8)) / zoom;
    const top = Math.max(8, Math.min(y, window.innerHeight - menuHeight - 8)) / zoom;
    menu.style.left = `${Math.round(left)}px`;
    menu.style.top = `${Math.round(top)}px`;
    menu.style.right = 'auto';
    menu.style.bottom = 'auto';
    button.setAttribute('aria-expanded', 'true');
  }

  function renderCreateButtons() {
    const visible = Boolean(state.selected);
    ['createFeature', 'createEcosystem', 'createPlan'].forEach((id) => {
      const button = $(id);
      if (button) button.hidden = !visible;
    });
  }

  function openCreateDialog(kind) {
    if (!state.selected) return;
    state.createKind = kind;
    const config = {
      feature: { title: 'Create feature', copy: 'Create a new feature file inside the selected draft.', placeholder: 'my-feature', value: 'new-feature' },
      ecosystem: { title: 'Create ecosystem', copy: 'Create a new ecosystem inside the selected draft.', placeholder: 'my-ecosystem', value: 'new-ecosystem' },
      plan: { title: 'Create plan', copy: 'Create a new plan file inside the selected draft.', placeholder: 'my-plan', value: 'new-plan' },
    }[kind];
    $('createItemEyebrow').textContent = 'DRAFT / CREATE';
    $('createItemTitle').textContent = config.title;
    $('createItemCopy').textContent = config.copy;
    $('createItemName').placeholder = config.placeholder;
    $('createItemName').value = config.value;
    $('createItemError').hidden = true;
    $('createItemDialog').showModal();
  }

  function slugify(value) {
    return String(value || '').trim().toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '');
  }

  async function saveCreateItem() {
    if (!state.selected || !state.createKind) return;
    const rawName = $('createItemName').value.trim();
    const slug = slugify(rawName);
    if (!slug) {
      $('createItemError').hidden = false;
      $('createItemError').textContent = 'Name is required.';
      return;
    }
    const displayName = rawName || slug;
    const workspace = state.selected.folder;
    const button = $('createItemSave');
    button.disabled = true;
    $('createItemError').hidden = true;
    try {
      if (state.createKind === 'feature') {
        const featurePath = `${workspace}/${slug}.rfl`;
        const content = `Feature: ${displayName}\n\n  ${displayName} feature.\n`;
        await api('/tests-api/api/feature/source', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ feature: featurePath, content }),
        });
        window.location.href = `/feature-edit.html?feature=${encodeURIComponent(featurePath)}&project=${encodeURIComponent(projectName)}&draft=${encodeURIComponent(state.selected.id)}`;
      } else if (state.createKind === 'plan') {
        const planPath = `${workspace}/${slug}.yaml`;
        const content = `name: ${slug}\ndisplayName: ${displayName}\ndescription: New plan\nfeatures: []\n`;
        await api('/tests-api/api/feature/plan/source', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ plan: planPath, content }),
        });
        window.location.href = `/plan-edit.html?plan=${encodeURIComponent(planPath)}&project=${encodeURIComponent(projectName)}&draft=${encodeURIComponent(state.selected.id)}`;
      } else {
        const content = JSON.stringify({ name: slug }, null, 2) + '\n';
        await api('/launcher-api/api/ecosystems/source', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ projectId: workspace, name: slug, content }),
        });
        window.location.href = `/ecosystem-edit.html?ecosystem=${encodeURIComponent(slug)}&workspace=${encodeURIComponent(workspace)}&project=${encodeURIComponent(projectName)}&draft=${encodeURIComponent(state.selected.id)}`;
      }
    } catch (error) {
      $('createItemError').hidden = false;
      $('createItemError').textContent = `Could not create ${state.createKind}: ${error.message}`;
    } finally {
      button.disabled = false;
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
      api('/tests-api/api/feature/catalog'),
      api('/launcher-api/api/ecosystems'),
      api('/tests-api/api/feature/plan/plans'),
    ]);

    if (projects.status === 'fulfilled') {
      state.project = projects.value.find((project) => (project.projectId || project.name) === projectName) || null;
    }
    if (features.status === 'fulfilled' && Array.isArray(features.value)) {
      state.allFeatures = features.value
        .map((item) => {
          const feature = typeof item === 'string' ? item : item.feature;
          if (!feature) return null;
          const scenarios = typeof item === 'string' ? [] : (item.scenarios || []);
          const steps = scenarios.reduce((total, scenario) => total + (Number(scenario.steps) || 0), 0);
          return { feature, name: typeof item === 'string' ? '' : (item.name || ''), steps };
        })
        .filter(Boolean);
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
    triggerCheckout();
    await loadPlanRuns();
    window.setInterval(() => {
      if (!document.hidden) loadPlanRuns();
    }, 2000);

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
      const git = state.project?.integrationType === 'git';
      $('draftApplyNote').textContent = git
        ? 'The draft is committed to a new Git branch and a merge request is created in GitLab. The draft folder is deleted only after the merge request is created.'
        : 'The draft folder is deleted after the files are applied. The project folder keeps its .git metadata.';
      $('draftMergeLink').hidden = true;
      $('draftApplyConfirm').disabled = state.applyChanges.length === 0;
      $('draftApplyConfirm').textContent = git ? 'Create merge request' : 'Apply draft';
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
      const result = await api(draftUrl(`/${state.applyTarget.id}/apply`), { method: 'POST' });
      if (result?.mergeRequestUrl) {
        const link = $('draftMergeLink');
        link.href = result.mergeRequestUrl;
        link.hidden = false;
        $('draftApplyConfirm').textContent = 'Merge request created';
        $('draftApplyConfirm').disabled = true;
        return;
      }
      $('draftApplyDialog').close();
      window.location.href = `/project.html?project=${encodeURIComponent(projectName)}`;
    } catch (error) {
      $('draftApplyError').hidden = false;
      $('draftApplyError').textContent = `Could not apply draft: ${error.message}`;
    } finally {
      button.disabled = false;
    }
  }

  $('createFeature').addEventListener('click', () => openCreateDialog('feature'));
  $('createEcosystem').addEventListener('click', () => openCreateDialog('ecosystem'));
  $('createPlan').addEventListener('click', () => openCreateDialog('plan'));
  $('createItemClose').addEventListener('click', () => $('createItemDialog').close());
  $('createItemCancel').addEventListener('click', () => $('createItemDialog').close());
  $('createItemSave').addEventListener('click', saveCreateItem);
  $('createItemDialog').addEventListener('click', (event) => {
    if (event.target === $('createItemDialog')) $('createItemDialog').close();
  });
  document.addEventListener('pointermove', (event) => {
    state.pointerX = event.clientX;
    state.pointerY = event.clientY;
  }, { passive: true });
  $('exitDraftBtn').addEventListener('click', () => {
    window.location.href = `/project.html?project=${encodeURIComponent(projectName)}`;
  });
  document.addEventListener('click', (event) => {
    const menu = $('draftContextMenu');
    if (!menu || menu.hidden) return;
    if (!event.target.closest('.draft-context-menu') && !event.target.closest('[data-action="open-menu"]')) {
      menu.hidden = true;
    }
  });
  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape') {
      const menu = $('draftContextMenu');
      if (menu) menu.hidden = true;
    }
  });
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

  $('projectPlans').addEventListener('click', (event) => {
    const expansion = event.target.closest('[data-plan-expansion-run]');
    if (!expansion) return;
    const runId = expansion.dataset.planExpansionRun;
    const scenario = event.target.closest('[data-plan-scenario-index]');
    if (scenario) {
      const key = `${runId}:${scenario.dataset.planFeatureIndex}:${scenario.dataset.planScenarioIndex}`;
      if (state.expandedPlanScenarios.has(key)) state.expandedPlanScenarios.delete(key);
      else state.expandedPlanScenarios.add(key);
      renderPlans();
      return;
    }
    const feature = event.target.closest('[data-plan-feature-index]');
    if (feature) {
      const key = `${runId}:${feature.dataset.planFeatureIndex}`;
      if (state.expandedPlanFeatures.has(key)) state.expandedPlanFeatures.delete(key);
      else state.expandedPlanFeatures.add(key);
      renderPlans();
    }
  });

  load();
})();
