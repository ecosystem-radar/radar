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

  const PLAN_RUNS = '/tests-api/api/feature/plan/runs';
  const $ = (id) => document.getElementById(id);

  const state = {
    plans: [],
    expanded: new Set(),
    expandedFeatures: new Set(),
    expandedScenarios: new Set(),
    listTimer: null,
  };

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, (char) => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
    }[char]));
  }

  function icon(name) {
    return `<svg class="icon"><use href="#i-${name}"/></svg>`;
  }

  async function api(path) {
    const response = await fetch(path, { cache: 'no-store', headers: { Accept: 'application/json' } });
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    return response.json();
  }

  function statusTone(status) {
    if (status === 'PASSED') return 'ok';
    if (status === 'FAILED') return 'danger';
    if (status === 'RUNNING') return 'warn';
    return 'neutral';
  }

  function progress(completed, total) {
    const done = Number(completed) || 0;
    const all = Number(total) || 0;
    return all ? Math.min(100, Math.round((done / all) * 100)) : 0;
  }

  function statusLabel(status) {
    if (status === 'NOT_RUN') return 'not run';
    return String(status || 'not run').toLowerCase();
  }

  function stepList(steps) {
    if (!steps?.length) return '<div class="control-expand-empty">No steps reported yet.</div>';
    return `<div class="control-step-list">${steps.map((step) => {
      const status = step.status || 'NOT_RUN';
      return `<div class="control-step is-${status.toLowerCase()}">
        <span class="control-step-dot"></span>
        <code>${escapeHtml([step.keyword, step.text].filter(Boolean).join(' '))}</code>
        <span class="control-step-status">${statusLabel(status)}</span>
        ${step.error ? `<span class="control-step-error" title="${escapeHtml(step.error)}">${escapeHtml(step.error)}</span>` : ''}
      </div>`;
    }).join('')}</div>`;
  }

  function scenarioError(scenario) {
    const errors = (scenario.steps || []).filter((step) => step.error);
    if (!errors.length) {
      return scenario.status === 'FAILED'
        ? '<div class="control-scenario-error">Scenario failed without a step error.</div>'
        : '';
    }
    return `<div class="control-scenario-error">${errors.map((step) => `
      <div><strong>${escapeHtml([step.keyword, step.text].filter(Boolean).join(' '))}</strong><span>${escapeHtml(step.error)}</span></div>`).join('')}</div>`;
  }

  function scenarioList(plan, feature, featureIndex) {
    const scenarios = feature.featureResult?.scenarios || [];
    if (!scenarios.length) return '<div class="control-expand-empty">No scenarios reported yet.</div>';
    return `<div class="control-scenario-list">${scenarios.map((scenario, scenarioIndex) => {
      const status = scenario.status || 'NOT_RUN';
      const key = `${plan.id}:${featureIndex}:${scenarioIndex}`;
      const open = state.expandedScenarios.has(key);
      return `<div class="control-scenario is-${status.toLowerCase()} ${open ? 'is-open' : ''}"
                   data-feature-index="${featureIndex}" data-scenario-index="${scenarioIndex}">
        <div class="control-scenario-head">
          <span class="control-scenario-dot"></span>
          <strong>${escapeHtml(scenario.name || 'Scenario')}</strong>
          <span class="control-scenario-status">${statusLabel(status)}</span>
          <span class="control-scenario-arrow">${open ? '−' : '+'}</span>
        </div>
        ${open ? `<div class="control-scenario-detail">${stepList(scenario.steps)}${scenarioError(scenario)}</div>` : ''}
      </div>`;
    }).join('')}</div>`;
  }

  function featureStatusRows(plan) {
    const features = plan.featureStatuses || plan.features || [];
    if (!features.length) return '<div class="control-expand-empty">No features reported yet.</div>';
    return `<div class="control-feature-status-list">${features.map((feature, index) => {
      const status = feature.status || 'NOT_RUN';
      const key = `${plan.id}:${index}`;
      const open = state.expandedFeatures.has(key);
      const canOpen = Boolean(feature.featureResult) || Boolean(feature.error);
      return `<div class="control-feature-status is-${status.toLowerCase()} ${canOpen ? 'is-clickable' : ''} ${open ? 'is-open' : ''}"
                   data-feature-index="${index}">
        <div class="control-feature-status-head">
          <span class="control-feature-status-dot"></span>
          <span class="control-feature-status-name">${escapeHtml(feature.feature)}</span>
          <span class="control-feature-status-eco">${escapeHtml(feature.ecosystem || '')}</span>
          <span class="control-feature-status-label">${statusLabel(status)}</span>
          ${canOpen ? `<span class="control-feature-status-arrow">${open ? '−' : '+'}</span>` : ''}
        </div>
        ${open ? `<div class="control-feature-detail">
          ${feature.error
            ? `<div class="control-scenario-error">${escapeHtml(feature.error)}</div>`
            : scenarioList(plan, feature, index)}
        </div>` : ''}
      </div>`;
    }).join('')}</div>`;
  }

  function planExpansion(plan) {
    const pct = progress(plan.completedFeatures, plan.totalFeatures);
    return `<tr class="control-expansion-row"><td colspan="5"><div class="control-expansion">
      <div class="control-expand-head">
        <div><span class="eyebrow">CURRENT FEATURE</span><strong>${escapeHtml(plan.currentFeature || 'Waiting for next feature')}</strong></div>
        <div class="control-expand-progress"><span>${pct}%</span><div class="progress-track"><div class="progress-fill" style="width:${pct}%"></div></div></div>
      </div>
      <div class="control-expand-subhead">All plan features</div>
      ${featureStatusRows(plan)}
    </div></td></tr>`;
  }

  function renderPlans() {
    const body = $('runningPlansBody');
    if (!body) return;
    body.innerHTML = state.plans.length
      ? state.plans.map((run) => {
          const key = `plan:${run.id}`;
          const pct = progress(run.completedFeatures, run.totalFeatures);
          const row = `<tr data-run-kind="plan" data-run-id="${escapeHtml(run.id)}">
            <td><div class="ground-table-name"><span class="ground-table-icon">${icon('play')}</span><span>${escapeHtml(run.name || run.planPath)}</span></div><code class="control-run-path">${escapeHtml(run.planPath || '')}</code></td>
            <td>${escapeHtml(run.currentFeature || run.currentEcosystem || '—')}</td>
            <td><div class="control-run-progress"><span>${pct}%</span><div class="progress-track"><div class="progress-fill" style="width:${pct}%"></div></div></div></td>
            <td><span class="status-pill ${statusTone(run.status)}">${escapeHtml(run.status || '—')}</span></td>
            <td class="ground-table-arrow">${icon('arrow')}</td>
          </tr>`;
          return row + (state.expanded.has(key) ? planExpansion(run) : '');
        }).join('')
      : '<tr><td colspan="5"><div class="empty-inline">No running plans.</div></td></tr>';
  }

  async function loadRuns() {
    try {
      state.plans = await api(PLAN_RUNS);
    } catch (error) {
      state.plans = [];
    }
    renderPlans();
  }

  function toggle(set, key) {
    if (set.has(key)) set.delete(key);
    else set.add(key);
  }

  function bind() {
    $('runningPlansBody')?.addEventListener('click', (event) => {
      const row = event.target.closest('tr[data-run-id]');
      if (!row) return;
      const planId = row.dataset.runId;
      const scenario = event.target.closest('[data-scenario-index]');
      if (scenario) {
        toggle(state.expandedScenarios, `${planId}:${scenario.dataset.featureIndex}:${scenario.dataset.scenarioIndex}`);
        renderPlans();
        return;
      }
      const feature = event.target.closest('[data-feature-index]');
      if (feature) {
        toggle(state.expandedFeatures, `${planId}:${feature.dataset.featureIndex}`);
        renderPlans();
        return;
      }
      toggle(state.expanded, `${row.dataset.runKind}:${planId}`);
      renderPlans();
    });
    loadRuns();
    state.listTimer = window.setInterval(loadRuns, 2000);
  }

  bind();
})();
