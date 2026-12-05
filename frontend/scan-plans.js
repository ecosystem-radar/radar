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
  const API = '/tests-api/api/feature/plan';
  const state = { plans: [], featureMeta: new Map(), query: '', projectFilter: '', projects: [], selected: null, run: null, timer: null, view: 'list' };

  const $ = (id) => document.getElementById(id);
  const escapeHtml = (value) => String(value ?? '')
    .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;').replaceAll("'", '&#39;');
  const icon = (name, extra = '') => `<svg class="icon ${extra}" aria-hidden="true"><use href="#i-${name}"/></svg>`;
  const toast = (text, tone = 'ok') => {
    const el = $('toast');
    el.textContent = text;
    el.className = `toast show ${tone}`;
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => { el.className = 'toast'; }, 4200);
  };
  const api = async (url, options = {}) => {
    const response = await fetch(url, options);
    const body = await response.json().catch(() => null);
    if (!response.ok) throw new Error(body?.error || body?.message || `HTTP ${response.status}`);
    return body;
  };
  const selectedPlan = () => state.plans.find((plan) => plan.path === state.selected) || null;
  const running = () => state.run?.status === 'RUNNING';

  async function loadPlans() {
    try {
      const [plans, catalog] = await Promise.all([
        api(`${API}/plans`),
        api('/tests-api/api/feature/catalog').catch(() => []),
      ]);
      state.plans = plans;
      state.featureMeta = new Map((catalog || []).map((feature) => [feature.feature, feature]));
      if ($('sidebarPlans')) $('sidebarPlans').textContent = String(state.plans.length);
      if (state.selected && !state.plans.some((plan) => plan.path === state.selected)) {
        state.selected = null;
        state.view = 'list';
        state.run = null;
      }
      render();
    } catch (error) {
      toast(`Could not load plans: ${error.message}`, 'error');
    }
  }

  function visiblePlans() {
    const query = state.query.trim().toLowerCase();
    return state.plans.filter((plan) => {
      if (state.projectFilter && plan.projectId !== state.projectFilter) return false;
      return !query || `${plan.name} ${plan.displayName || ''} ${plan.path} ${plan.description || ''}`.toLowerCase().includes(query);
    });
  }

  async function loadProjectFilter() {
    try {
      const projects = await api('/api/projects');
      state.projects = projects;
      const select = $('planProjectFilter');
      select.innerHTML = '<option value="">All projects</option>' + projects.map((project) =>
        `<option value="${escapeHtml(project.projectId || project.name)}">${escapeHtml(project.projectId || project.name)}</option>`).join('');
      try {
        const auth = await api('/api/auth/status');
        if (auth.defaultProject && projects.some((project) => (project.projectId || project.name) === auth.defaultProject)) {
          select.value = auth.defaultProject;
          state.projectFilter = auth.defaultProject;
        }
      } catch (error) {
        // Default project is optional.
      }
      select.addEventListener('change', () => {
        state.projectFilter = select.value;
        render();
      });
      render();
    } catch (error) {
      // Filter is optional when radar-central is unavailable.
    }
  }

  function planEcosystems(plan) {
    return [...new Set(plan.features.map((feature) => feature.ecosystem))];
  }

  function render() {
    $('detailTab').hidden = !state.selected;
    $('plansTab').classList.toggle('active', state.view === 'list');
    $('detailTab').classList.toggle('active', state.view === 'detail');
    $('plansView').hidden = state.view !== 'list';
    $('detailView').hidden = state.view !== 'detail' || !state.selected;
    if (state.view === 'list') renderList();
    else renderDetail();
  }

  function renderList() {
    const plans = visiblePlans();
    $('plansBody').innerHTML = plans.map((plan) => `
      <tr data-plan="${escapeHtml(plan.path)}">
        <td>
          <div class="plan-row-title"><span class="project-badge">${escapeHtml(plan.projectId || 'radar-project')}</span><span class="plan-row-name">${escapeHtml(plan.displayName || plan.name)}</span></div>
        </td>
        <td><div class="plan-ecosystems">${planEcosystems(plan).map((ecosystem) => `<span class="plan-ecosystem">${escapeHtml(ecosystem)}</span>`).join('')}</div></td>
        <td class="plan-row-arrow">${icon('arrow')}</td>
      </tr>`).join('') || `<tr><td colspan="3"><div class="empty-state"><h3>No plans match</h3><p>Try a different name.</p></div></td></tr>`;
    document.querySelectorAll('#plansBody tr[data-plan]').forEach((row) => {
      row.addEventListener('click', () => {
        state.selected = row.dataset.plan;
        state.view = 'detail';
        state.run = null;
        render();
      });
    });
  }

  function renderDetail() {
    const plan = selectedPlan();
    if (!plan) return;
    $('detailName').textContent = plan.displayName || plan.name;
    $('detailDescription').textContent = plan.description || 'No description provided.';
    const ecosystems = planEcosystems(plan);
    $('metaFeatures').textContent = String(plan.features.length);
    $('metaEcosystems').textContent = String(ecosystems.length);
    const completed = state.run?.completedFeatures || 0;
    const total = state.run?.totalFeatures || plan.features.length;
    $('metaProgress').textContent = `${completed} / ${total}`;
    const status = state.run?.status || 'ready';
    $('metaStatus').textContent = status;
    $('metaStatus').className = `plan-meta-status ${status}`;
    $('detailRunState').textContent = status;
    $('planProgress').style.width = `${total ? Math.round((completed / total) * 100) : 0}%`;
    const editPlan = $('editPlanBtn');
    if (editPlan) editPlan.href = `/plan-edit.html?plan=${encodeURIComponent(plan.path)}`;
    $('runPlanBtn').disabled = running();
    $('backBtn').disabled = running();
    $('plansTab').disabled = running();
    $('planList').innerHTML = plan.features.map((item, index) => {
      const done = state.run?.features?.[index] || null;
      let itemStatus = 'READY';
      if (done) itemStatus = done.status;
      else if (running() && index === completed) itemStatus = 'RUNNING';
      const scenarios = done?.featureResult?.scenarios || [];
      const featurePath = item.feature.startsWith(plan.projectId + "/") ? item.feature : `${plan.projectId}/${item.feature}`;
      const meta = state.featureMeta.get(featurePath) || {};
      return `
        <article class="plan-feature" data-feature="${escapeHtml(featurePath)}" tabindex="0" role="link" aria-label="Edit ${escapeHtml(meta.name || item.feature)}">
          <div class="plan-feature-head">
            <span class="plan-feature-index">${String(index + 1).padStart(2, '0')}</span>
            <span class="plan-feature-copy">
              <strong>${escapeHtml(meta.name || item.feature)}</strong>
              <small>${escapeHtml(meta.description || item.feature)}</small>
            </span>
            <span class="plan-feature-status ${itemStatus}">${itemStatus === 'RUNNING' ? icon('spinner', 'spinner-icon') + ' RUNNING' : itemStatus}</span>
          </div>
          ${scenarios.length ? `<div class="plan-scenarios">${scenarios.map((scenario) => `<div class="plan-scenario ${escapeHtml(scenario.status)}"><span>${escapeHtml(scenario.status)}</span><span>${escapeHtml(scenario.name)}</span></div>`).join('')}</div>` : ''}
          ${done?.error ? `<div class="plan-error">${escapeHtml(done.error)}</div>` : ''}
        </article>`;
    }).join('');
    $('planList').querySelectorAll('.plan-feature[data-feature]').forEach((card) => {
      const openFeature = () => {
        window.location.href = `/feature-edit.html?feature=${encodeURIComponent(card.dataset.feature)}`;
      };
      card.addEventListener('click', openFeature);
      card.addEventListener('keydown', (event) => {
        if (event.key !== 'Enter' && event.key !== ' ') return;
        event.preventDefault();
        openFeature();
      });
    });
  }

  async function startPlan() {
    const plan = selectedPlan();
    if (!plan || running()) return;
    try {
      state.run = await api(`${API}/start?plan=${encodeURIComponent(plan.path)}`, { method: 'POST' });
      render();
      poll();
    } catch (error) {
      toast(`Could not start plan: ${error.message}`, 'error');
    }
  }

  function poll() {
    clearTimeout(state.timer);
    if (!state.run?.id || !running()) return;
    state.timer = setTimeout(async () => {
      try {
        state.run = await api(`${API}/runs/${encodeURIComponent(state.run.id)}`);
        render();
        if (running()) poll();
        else toast(`Plan ${state.run.status.toLowerCase()}.`, state.run.status === 'PASSED' ? 'ok' : 'error');
      } catch (error) {
        toast(`Progress poll failed: ${error.message}`, 'error');
      }
    }, 1500);
  }

  $('planSearch').addEventListener('input', (event) => {
    state.query = event.target.value;
    renderList();
  });
  $('plansTab').addEventListener('click', () => {
    if (running()) return;
    state.view = 'list';
    render();
  });
  $('detailTab').addEventListener('click', () => {
    if (!state.selected || running()) return;
    state.view = 'detail';
    render();
  });
  $('backBtn').addEventListener('click', () => {
    if (running()) return;
    state.selected = null;
    state.view = 'list';
    state.run = null;
    render();
  });
  $('runPlanBtn').addEventListener('click', startPlan);
  $('refreshBtn')?.addEventListener('click', async () => {
    await loadPlans();
    toast('Plans refreshed.', 'ok');
  });

  loadPlans();
  loadProjectFilter();
})();
