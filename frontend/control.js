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

  const PAGE = document.body.dataset.page || 'ground';
  const ECOSYSTEM_STORAGE = 'radar.ecosystem';
  const ECO_API = '/launcher-api/api/ecosystems';
  const ORCHESTRATOR_API = '/orchestrator-api/api/grounds';
  const RUNNER = '/tests-api/api/feature';
  const STATUS_INTERVAL_MS = 3000;
  const GROUNDS_INTERVAL_MS = 1000;
  const RUNNER_INTERVAL_MS = 30000;
  const START_TIMEOUT_MS = 15 * 60 * 1000;

  const state = {
    ecosystems: [],
    ecosystem: 'radar-selftesting',
    groundStatuses: {},
    groundSelected: false,
    expandedGrounds: new Set(),
    hasRouter: false,
    inventory: null,
    status: null,
    statusError: null,
    catalog: [],
    catalogError: null,
    query: '',
    projectFilter: '',
    runnerOnline: false,
    busy: false,
    phase: 'idle',
    activeFeature: null,
    lastResult: null,
    runError: null,
    runStartedAt: null,
    startPromise: null,
    lastPoll: null,
    launcherOnline: false,
    expandedScenarios: new Set(),
    logComponent: null,
    logTail: 250,
    logTimer: null,
    logLoading: false,
    logRequest: 0,
    logText: '',
  };

  const $ = (id) => document.getElementById(id);
  const ecosystemBase = () => `${ECO_API}/${encodeURIComponent(state.ecosystem)}`;
  const orchestratorBase = () => `${ORCHESTRATOR_API}/${encodeURIComponent(state.ecosystem)}`;

  const icon = (name, extra = '') =>
    `<svg class="icon ${extra}" aria-hidden="true"><use href="#i-${name}"/></svg>`;

  const escapeHtml = (value) =>
    String(value ?? '')
      .replaceAll('&', '&amp;')
      .replaceAll('<', '&lt;')
      .replaceAll('>', '&gt;')
      .replaceAll('"', '&quot;')
      .replaceAll("'", '&#39;');

  const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

  async function api(url, options = {}) {
    const response = await fetch(url, {
      cache: 'no-store',
      ...options,
      headers: {
        Accept: 'application/json',
        ...(options.headers || {}),
      },
    });
    const text = await response.text();
    let body = null;
    if (text) {
      try {
        body = JSON.parse(text);
      } catch {
        body = text;
      }
    }
    if (!response.ok) {
      const message = body && typeof body === 'object'
        ? body.error || body.message || JSON.stringify(body)
        : body || `HTTP ${response.status}`;
      throw new Error(message);
    }
    return body;
  }

  function kindIcon(kind) {
    switch (kind) {
      case 'database': return 'database';
      case 'kafka': return 'kafka';
      case 'mock': return 'layers';
      case 'docker-service': return 'cube';
      case 'router': return 'route';
      default: return 'server';
    }
  }

  function keywordClass(keyword) {
    const value = String(keyword || '').toLowerCase();
    if (['given', 'when'].includes(value)) return 'when';
    if (value === 'then') return 'then';
    if (value === 'but') return 'but';
    return 'and';
  }

  function renderStepText(value) {
    return String(value ?? '')
      .split(/('[^']*'|"[^"]*")/)
      .map((part, index) => index % 2 === 1
        ? `<span class="step-param">${escapeHtml(part)}</span>`
        : escapeHtml(part))
      .join('');
  }

  function statusTone(value) {
    const normalized = String(value || '').toUpperCase();
    if (['UP', 'PASSED', 'ATTACHED', 'ONLINE', 'HEALTHY'].includes(normalized)) return 'ok';
    if (['STARTING', 'PENDING', 'SKIPPED', 'PREPARING', 'STOPPING'].includes(normalized)) return 'warn';
    if (['FAILED', 'UNHEALTHY', 'ERROR', 'OFFLINE'].includes(normalized)) return 'error';
    if (['RUNNING'].includes(normalized)) return 'running';
    return 'muted';
  }

  function pill(value, fallback = '—') {
    const label = value || fallback;
    return `<span class="status-pill ${statusTone(label)}">${escapeHtml(label)}</span>`;
  }

  function dot(tone) {
    return `<span class="status-dot ${tone}"></span>`;
  }

  function msText(ms) {
    if (ms === null || ms === undefined) return '—';
    const value = Number(ms);
    if (!Number.isFinite(value)) return '—';
    if (value < 1000) return `${value} ms`;
    return `${(value / 1000).toFixed(1)} s`;
  }

  function clock(iso) {
    if (!iso) return '—';
    const date = new Date(iso);
    if (Number.isNaN(date.getTime())) return '—';
    return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
  }

  function toast(message, kind = '') {
    const el = $('toast');
    if (!el) return;
    el.textContent = message;
    el.className = `toast show ${kind}`;
    window.clearTimeout(toast.timer);
    toast.timer = window.setTimeout(() => {
      el.className = 'toast';
    }, 4200);
  }

  function setText(id, value) {
    const el = $(id);
    if (el) el.textContent = value;
  }

  function lastScenarioStatus(feature, scenarioName) {
    if (!state.lastResult || state.lastResult.feature !== feature) return null;
    const match = (state.lastResult.scenarios || []).find((item) => item.name === scenarioName);
    return match ? match.status : null;
  }

  function featuresCount() {
    return state.catalog.length;
  }

  function scenarioCount() {
    return state.catalog.reduce((total, feature) => total + (feature.scenarios || []).length, 0);
  }

  function renderRunner() {
    if (PAGE === 'ground') {
      const dotEl = $('launcherDot');
      if (dotEl) dotEl.className = `runner-dot ${state.launcherOnline ? 'online' : 'offline'}`;
      setText('launcherStatus', state.launcherOnline ? 'Online' : 'Offline');
      setText('sidebarLauncher', state.launcherOnline ? 'online' : 'offline');
      return;
    }
    const online = state.runnerOnline;
    const dotEl = $('runnerDot');
    if (dotEl) dotEl.className = `runner-dot ${online ? 'online' : 'offline'}`;
    setText('runnerStatus', online ? 'Online' : 'Offline');
    setText('sidebarRunner', online ? 'online' : 'offline');
  }

  function runBlocked() {
    return state.busy || !state.runnerOnline || state.status?.overall !== 'UP';
  }

  function renderEcosystemContext() {
    setText('ecosystemName', state.ecosystem);
    setText('heroEcosystem', state.ecosystem);
    setText('sidebarEcosystem', state.ecosystem);
    setText('sidebarRouter', state.hasRouter ? ':24000' : '—');
    setText('contextEcosystem', state.ecosystem);
    const manage = $('manageGround');
    if (manage) manage.href = `/ground.html?ecosystem=${encodeURIComponent(state.ecosystem)}`;
    const navGround = $('navGround');
    if (navGround) navGround.href = `/ground.html?ecosystem=${encodeURIComponent(state.ecosystem)}`;
    const navTest = $('navTestConsole');
    if (navTest) navTest.href = `/features.html?ecosystem=${encodeURIComponent(state.ecosystem)}`;
    const note = $('ecosystemNote');
    if (note) {
      if (PAGE === 'ground') {
        note.innerHTML = state.hasRouter
          ? `${icon('route')}<span>Single-ground mode · starting ${escapeHtml(state.ecosystem)} recreates its ground. Inspect features in the project workspace.</span>`
          : `${icon('alert')}<span>Single-ground mode · ${escapeHtml(state.ecosystem)} has no router; database and other non-GraphQL feature steps remain available.</span>`;
      } else {
        note.innerHTML = state.hasRouter
          ? `${icon('route')}<span>Features run against ${escapeHtml(state.ecosystem)} and its router. Manage or start the ground in <a href="/ground.html?ecosystem=${encodeURIComponent(state.ecosystem)}">Ground</a>.</span>`
          : `${icon('alert')}<span>${escapeHtml(state.ecosystem)} has no router; feature runs using database and other non-GraphQL steps remain available.</span>`;
      }
    }
  }

  function renderStats() {
    const status = state.status;
    const components = status?.components || [];
    const up = components.filter((component) => component.status === 'UP').length;
    const total = components.length;
    const overall = status?.overall || (state.statusError ? 'OFFLINE' : '—');
    const tone = statusTone(overall);

    setText('statGroundValue', state.ecosystem);
    const groundValue = $('statGroundValue');
    if (groundValue) groundValue.className = 'stat-value ecosystem-name';
    setText('statGroundSub', status ? `${overall} · ${components.length} components` : 'launcher not reachable');

    setText('statComponentsValue', total ? `${up} / ${total}` : '—');
    setText('statComponentsSub', total ? `${Math.max(0, total - up)} pending · ${up} ready` : 'waiting for ground');

    setText('statScenariosValue', state.catalogError ? '—' : String(scenarioCount()));
    setText('statScenariosSub', state.catalogError ? 'catalog unavailable' : `${featuresCount()} feature${featuresCount() === 1 ? '' : 's'}`);

    const result = state.lastResult;
    const runTone = result ? statusTone(result.status) : 'muted';
    setText('statRunValue', result ? result.status : (state.busy ? state.phase.toUpperCase() : '—'));
    const runValue = $('statRunValue');
    if (runValue) runValue.className = `stat-value stat-value-small ${runTone}`;
    setText('statRunSub', result ? `${msText(result.durationMs)} · ${result.feature}` : (state.busy ? 'execution in progress' : 'no runs yet'));
  }

  function archLabel(value) {
    const normalized = String(value || '').toLowerCase();
    if (normalized === 'aarch64' || normalized === 'arm64') return 'arm64';
    if (normalized === 'x86_64' || normalized === 'amd64') return 'amd64';
    return normalized || 'unknown';
  }

  function archClass(value) {
    const label = archLabel(value);
    return label === 'arm64' || label === 'amd64' ? label : 'unknown';
  }

  function renderStatus() {
    const status = state.status;
    const overall = status?.overall || (state.statusError ? 'OFFLINE' : 'STOPPED');
    const components = status?.components || [];
    const total = components.length;
    const up = components.filter((component) => component.status === 'UP').length;
    const pct = total ? Math.round((up / total) * 100) : 0;

    const badge = $('groundBadge');
    if (badge) {
      badge.className = `status-pill ${statusTone(overall)}`;
      badge.textContent = overall;
    }

    setText('contextStatus',
      state.statusError ? 'launcher unavailable'
        : overall === 'UP' ? 'ready for feature runs'
        : overall === 'STARTING' ? 'ground starting'
        : overall === 'FAILED' ? 'ground failed — review logs in Ground'
        : 'start the ground in Ground');

    setText('startedAt', clock(status?.startedAt));
    setText('elapsed', status?.elapsed || '—');
    setText('upIn', status?.upIn || '—');
    setText('progressText', total ? `${up} / ${total} components ready` : 'waiting for ground');
    setText('progressPct', `${pct}%`);
    const bar = $('progressBar');
    if (bar) {
      bar.style.width = `${pct}%`;
      bar.className = `progress-fill ${up === total && total > 0 ? 'is-done' : ''}`;
    }
    setText('lastPoll', state.lastPoll ? `updated ${clock(state.lastPoll.toISOString())}` : '—');

    const startBtn = $('startGroundBtn');
    const stopBtn = $('stopGroundBtn');
    const transitioning = state.phase === 'starting' || state.phase === 'stopping' || state.busy;
    if (startBtn) {
      startBtn.disabled = transitioning || overall === 'UP' || overall === 'STARTING';
      startBtn.innerHTML = `${icon(state.phase === 'starting' ? 'spinner' : 'play', state.phase === 'starting' ? 'spinner-icon' : '')}<span>${state.phase === 'starting' ? 'Starting ecosystem…' : 'Start ecosystem'}</span>`;
    }
    if (stopBtn) {
      const live = components.some((component) => component.state === 'running' || component.status === 'UP' || component.status === 'STARTING');
      stopBtn.disabled = transitioning || !(overall === 'UP' || overall === 'STARTING' || overall === 'FAILED' || live);
    }

    const tbody = $('componentRows');
    if (!tbody) return;
    if (state.statusError) {
      tbody.innerHTML = `<tr><td colspan="6"><div class="empty-inline">${escapeHtml(state.statusError)}</div></td></tr>`;
      return;
    }
    if (!components.length) {
      tbody.innerHTML = '<tr><td colspan="6"><div class="empty-inline">No components yet. Start the ecosystem to see them come online.</div></td></tr>';
      return;
    }

    tbody.innerHTML = components.map((component) => {
      const tone = statusTone(component.status);
      const healthTone = statusTone(component.health === 'none' ? null : component.health);
      const kind = component.kind || 'service';
      return `
        <tr class="component-row" data-component="${escapeHtml(component.name)}" tabindex="0" title="View logs for ${escapeHtml(component.name)}">
          <td>
            <div class="comp-name">
              <span class="comp-type-icon ${escapeHtml(kind)}">${icon(kindIcon(kind))}</span>
              <div class="comp-copy">
                <span class="comp-name-text" title="${escapeHtml(component.name)}">${escapeHtml(component.name)}</span>
                <span class="comp-container" title="${escapeHtml(component.runtimeId || '')}">${escapeHtml(component.runtimeId || '')}</span>
              </div>
              <span class="comp-log-hint">${icon('terminal')}</span>
            </div>
          </td>
          <td><span class="kind-badge">${escapeHtml(kind)}</span></td>
          <td><span class="arch-badge ${archClass(component.architecture)}" title="Image: ${escapeHtml(component.image || 'unknown')}">${escapeHtml(archLabel(component.architecture))}</span></td>
          <td><span class="health-cell">${dot(healthTone)}${escapeHtml(component.health || 'none')}</span></td>
          <td>${pill(component.status)}</td>
          <td class="num">${escapeHtml(component.upIn || '—')}</td>
        </tr>`;
    }).join('');
  }


  function logNearBottom() {
    const el = $('logScroll');
    if (!el) return true;
    return el.scrollHeight - el.scrollTop - el.clientHeight < 60;
  }

  function scrollLogsToBottom() {
    const el = $('logScroll');
    if (el) el.scrollTop = el.scrollHeight;
  }

  async function loadLogs(forceScroll = false) {
    if (!state.logComponent || state.logLoading) return;
    const request = ++state.logRequest;
    state.logLoading = true;
    const stick = forceScroll || logNearBottom();
    const output = $('logOutput');
    if (output) output.textContent = state.logText || 'Loading logs…';
    try {
      const data = await api(`${orchestratorBase()}/units/${encodeURIComponent(state.logComponent)}/logs?tail=${state.logTail}`);
      if (request !== state.logRequest || !state.logComponent) return;
      state.logText = data.logs || '';
      setText('logTitle', data.ecosystemUnit || state.logComponent);
      setText('logKind', data.kind || '—');
      setText('logHealth', data.health || 'none');
      setText('logContainer', data.runtimeId || '—');
      const status = $('logStatus');
      if (status) {
        status.className = `status-pill ${statusTone(data.status)}`;
        status.textContent = data.status || '—';
      }
      if (output) output.textContent = state.logText || 'No log output yet.';
      setText('logUpdated', `updated ${clock(data.fetchedAt)}`);
      setText('logTruncated', data.truncated ? 'output truncated' : '');
      if (stick) requestAnimationFrame(scrollLogsToBottom);
    } catch (error) {
      if (request !== state.logRequest || !state.logComponent) return;
      state.logText = '';
      const status = $('logStatus');
      if (status) {
        status.className = 'status-pill error';
        status.textContent = 'ERROR';
      }
      if (output) output.textContent = `Could not load logs:\n${error.message}`;
      setText('logUpdated', 'not available');
      setText('logTruncated', '');
    } finally {
      state.logLoading = false;
    }
  }

  function openLogs(component) {
    if (!component) return;
    state.logComponent = component;
    state.logText = '';
    state.logTail = Number($('logTail')?.value) || 250;
    const overlay = $('logOverlay');
    if (overlay) {
      overlay.hidden = false;
      overlay.setAttribute('aria-hidden', 'false');
    }
    document.body.classList.add('log-open');
    setText('logTitle', component);
    setText('logKind', '—');
    setText('logHealth', '—');
    setText('logContainer', '—');
    setText('logUpdated', 'loading…');
    setText('logTruncated', '');
    const status = $('logStatus');
    if (status) { status.className = 'status-pill neutral'; status.textContent = '—'; }
    const output = $('logOutput');
    if (output) output.textContent = 'Loading logs…';
    loadLogs(true);
    clearInterval(state.logTimer);
    state.logTimer = setInterval(() => {
      if (!document.hidden && state.logComponent) loadLogs(false);
    }, 3000);
    $('logClose')?.focus();
  }

  function closeLogs() {
    state.logComponent = null;
    state.logText = '';
    state.logRequest++;
    state.logLoading = false;
    clearInterval(state.logTimer);
    state.logTimer = null;
    const overlay = $('logOverlay');
    if (overlay) {
      overlay.hidden = true;
      overlay.setAttribute('aria-hidden', 'true');
    }
    document.body.classList.remove('log-open');
  }

  async function copyLogs() {
    if (!state.logText) {
      toast('No log output to copy yet.', 'error');
      return;
    }
    try {
      await navigator.clipboard.writeText(state.logText);
      toast('Logs copied.', 'ok');
    } catch (error) {
      toast(`Could not copy logs: ${error.message}`, 'error');
    }
  }

  function scenarioKey(featurePath, scenarioName) {
    return `${featurePath}::${scenarioName}`;
  }

  function renderStepFlow(scenario) {
    const details = scenario.stepDetails || [];
    if (!details.length) {
      return '<div class="step-flow scenario-step-flow"><div class="empty-inline">Step details unavailable.</div></div>';
    }
    const rows = details.map((step, index) => `
      <div class="flow-step">
        <span class="flow-index">${String(index + 1).padStart(2, '0')}</span>
        <span class="flow-text"><span class="flow-keyword ${keywordClass(step.keyword)}">${escapeHtml(step.keyword)}</span> ${renderStepText(step.text)}</span>
      </div>`).join('');
    return `<div class="step-flow scenario-step-flow">${rows}</div>`;
  }

  async function loadProjectFilter() {
    const search = $('featureSearch');
    if (search) {
      search.addEventListener('input', () => {
        state.query = search.value;
        renderCatalog();
      });
    }
    try {
      const response = await fetch('/api/projects');
      if (!response.ok) return;
      state.projects = await response.json();
      const select = $('featureProjectFilter');
      if (!select) return;
      select.innerHTML = '<option value="">All projects</option>' + state.projects.map((project) =>
        `<option value="${escapeHtml(project.projectId || project.name)}">${escapeHtml(project.projectId || project.name)}</option>`).join('');
      try {
        const auth = await fetch('/api/auth/status').then((response) => response.json());
        if (auth.defaultProject && state.projects.some((project) => (project.projectId || project.name) === auth.defaultProject)) {
          select.value = auth.defaultProject;
          state.projectFilter = auth.defaultProject;
        }
      } catch (error) {
        // Default project is optional.
      }
      select.addEventListener('change', () => {
        state.projectFilter = select.value;
        renderCatalog();
      });
      renderCatalog();
    } catch (error) {
      // Project filtering is optional when radar-central is unavailable.
    }
  }

  function visibleCatalog() {
    const query = state.query.trim().toLowerCase();
    return state.catalog.filter((feature) => {
      if (state.projectFilter && feature.projectId !== state.projectFilter) return false;
      return !query || `${feature.name || ''} ${feature.feature || ''}`.toLowerCase().includes(query);
    });
  }

  function renderCatalog() {
    const list = $('scenarioList');
    if (!list) return;
    if (state.catalogError) {
      list.innerHTML = `<div class="empty-state"><div class="empty-icon">${icon('alert')}</div><h3>Runner catalog unavailable</h3><p>${escapeHtml(state.catalogError)}</p></div>`;
      setText('statScenariosValue', '—');
      setText('statScenariosSub', 'catalog unavailable');
      return;
    }
    const visible = visibleCatalog();
    if (!visible.length) {
      list.innerHTML = `<div class="empty-state"><div class="empty-icon">${icon('terminal')}</div><h3>No scenarios found</h3><p>Add a <code>.feature</code> under projects/radar-project/tests/features to populate the catalog.</p></div>`;
      return;
    }


    list.innerHTML = visible.map((feature, featureIndex) => {
      const featurePath = feature.feature;
      const scenarios = feature.scenarios || [];
      const isActive = state.busy && state.activeFeature === featurePath;
      const sameRun = state.lastResult && state.lastResult.feature === featurePath;
      const stepDetails = scenarios.reduce((total, scenario) => total + ((scenario.stepDetails || []).length), 0);
      const rows = scenarios.length ? scenarios.map((scenario) => {
        const status = lastScenarioStatus(featurePath, scenario.name);
        return `
          <div class="scenario-row">
            <span class="scenario-name">${escapeHtml(scenario.name)}</span>
            <span class="scenario-steps">${scenario.steps || 0} steps</span>
            ${status ? `<span class="status-dot ${statusTone(status)}"></span>` : ''}
          </div>`;
      }).join('') : '<div class="scenario-row"><span class="scenario-name">Feature scenario</span></div>';

      return `
        <article class="scenario-card ${isActive ? 'is-running' : ''} ${sameRun && state.lastResult.status === 'FAILED' ? 'is-failed' : ''}" style="animation-delay:${featureIndex * 40}ms" data-edit-feature="${escapeHtml(featurePath)}" tabindex="0" role="link" aria-label="Edit ${escapeHtml(feature.name || featurePath)}">
          <div class="feature-head">
            <span class="feature-icon" aria-hidden="true"><span class="feature-file-icon"></span></span>
            <div class="feature-copy">
              <h3 title="${escapeHtml(feature.name || featurePath)}">${escapeHtml(feature.name || featurePath)}</h3>
              <div class="feature-path"><span class="project-badge">${escapeHtml(feature.projectId || 'radar-project')}</span>${escapeHtml(featurePath)}</div>
            </div>
            <a class="btn btn-ghost feature-edit-btn" href="/feature-edit.html?feature=${encodeURIComponent(featurePath)}" title="Edit feature" aria-label="Edit feature">
              ${icon('terminal')}
              <span>Edit</span>
            </a>
          </div>
          <div class="scenario-rows">${rows}</div>
          <div class="feature-footer">
            <span class="feature-meta">${icon('layers')} ${scenarios.length || 1} scenario${(scenarios.length || 1) === 1 ? '' : 's'} · ${stepDetails || scenarios.reduce((n, s) => n + (s.steps || 0), 0)} steps</span>
          </div>
          ${sameRun ? `<div class="feature-result">${dot(statusTone(state.lastResult.status))} Last run ${escapeHtml(state.lastResult.status)} · ${msText(state.lastResult.durationMs)}</div>` : ''}
        </article>`;
    }).join('');

    list.querySelectorAll('.scenario-card[data-edit-feature]').forEach((card) => {
      const openEditor = () => {
        window.location.href = `/feature-edit.html?feature=${encodeURIComponent(card.dataset.editFeature)}`;
      };
      card.addEventListener('click', (event) => {
        if (event.target.closest('a')) return;
        openEditor();
      });
      card.addEventListener('keydown', (event) => {
        if (event.key !== 'Enter' && event.key !== ' ') return;
        event.preventDefault();
        openEditor();
      });
    });
  }

  function renderRunState() {
    const el = $('runState');
    if (!el) return;
    let label = 'idle';
    let tone = 'muted';
    if (state.busy) {
      label = state.phase === 'running' ? 'running' : state.phase === 'preparing' ? 'preparing' : 'working';
      tone = 'running';
    } else if (state.lastResult) {
      label = state.lastResult.status;
      tone = statusTone(state.lastResult.status);
    } else if (state.phase === 'starting') {
      label = 'starting';
      tone = 'running';
    }
    el.className = `run-state ${tone}`;
    el.textContent = label;
  }

  function renderResult() {
    const body = $('resultBody');
    if (!body) return;

    if (state.runError) {
      body.innerHTML = `
        <div class="result-error">${icon('alert')}<div><strong>Could not complete the run.</strong><br>${escapeHtml(state.runError)}</div></div>`;
      return;
    }

    if (state.busy) {
      const title = state.phase === 'running' ? 'Executing scenario…' : 'Preparing the feature run…';
      const detail = state.phase === 'running'
        ? 'The runner is executing every step against the live router. Results will appear here.'
        : 'Checking the ground and attaching the test runner.';
      body.innerHTML = `
        <div class="running-panel">
          <div class="running-orb">${icon('spinner', 'spinner-icon')}</div>
          <div class="running-copy"><h3>${title}</h3><p>${detail}</p></div>
          <span class="result-meta">${state.activeFeature ? escapeHtml(state.activeFeature) : ''}</span>
        </div>`;
      return;
    }

    const result = state.lastResult;
    if (!result) {
      body.innerHTML = `
        <div class="empty-state result-empty">
          <div class="empty-icon">${icon('terminal')}</div>
          <h3>No scenario has run yet</h3>
          <p>Start the ground in Ground, then run a feature here. Every scenario and step result will appear in this panel.</p>
        </div>`;
      return;
    }

    const scenarios = result.scenarios || [];
    const scenarioHtml = scenarios.map((scenario) => {
      const steps = scenario.steps || [];
      const stepsHtml = steps.map((step) => `
        <div class="step-row">
          <span class="step-status-dot ${escapeHtml(step.status)}"></span>
          <div class="step-main">
            <div class="step-text"><span class="step-keyword ${keywordClass(step.keyword)}">${escapeHtml(step.keyword)}</span> ${renderStepText(step.text)}</div>
            ${step.error ? `<div class="step-error">${escapeHtml(step.error)}</div>` : ''}
          </div>
          <span class="step-duration">${msText(step.durationMs)}</span>
        </div>`).join('');
      return `
        <div class="scenario-result">
          <div class="scenario-result-head">
            ${dot(statusTone(scenario.status))}
            <h4>${escapeHtml(scenario.name)}</h4>
            ${pill(scenario.status)}
            <span class="result-meta">${msText(scenario.durationMs)}</span>
          </div>
          <div class="steps">${stepsHtml}</div>
        </div>`;
    }).join('');

    body.innerHTML = `
      <div class="result-head">
        <div class="result-title">
          <span class="feature-icon">${icon('terminal')}</span>
          <div><h3>${escapeHtml(result.feature)}</h3><p>${scenarioCountFor(result)} scenario${scenarioCountFor(result) === 1 ? '' : 's'} · ${result.status === 'PASSED' ? 'all assertions passed' : 'review the failing step below'}</p></div>
        </div>
        <div class="result-summary">
          ${pill(result.status)}
          <span class="result-meta">${msText(result.durationMs)}</span>
        </div>
      </div>
      ${scenarioHtml}`;
  }

  function scenarioCountFor(result) {
    return (result.scenarios || []).length;
  }

  function renderAll() {
    renderRunner();
    renderEcosystemSelector();
    renderGroundLists();
    renderStatus();
    renderStats();
    renderCatalog();
    renderRunState();
    renderResult();
  }

  const GROUND_TAGS = {
    databases: 'DB',
    'graphql-servers': 'GraphQL',
    'http-rest-servers': 'HTTP',
    routers: 'Router',
    kafka: 'Kafka',
    'docker-services': 'Docker',
    'graphql-mock-services': 'Mock',
  };

  function groundChips(ecosystem) {
    const tags = ecosystem.tags || {};
    return Object.entries(tags)
      .filter(([, count]) => Number(count) > 0)
      .map(([key, count]) => `<span class="ground-chip">${escapeHtml(GROUND_TAGS[key] || key)} <b>${Number(count)}</b></span>`)
      .join('') || '<span class="ground-chip empty">—</span>';
  }

  function renderGroundTabs() {
    const list = $('groundsListView');
    const detail = $('groundDetailView');
    if (!list || !detail) return;
    const detailShown = !detail.hidden;
    $('groundsTab')?.classList.toggle('active', !detailShown);
    $('groundDetailTab')?.classList.toggle('active', detailShown);
    const detailTab = $('groundDetailTab');
    if (detailTab) {
      detailTab.hidden = !state.groundSelected;
      detailTab.textContent = state.ecosystem || 'Ground';
    }
  }

  function groundRow(ecosystem) {
    const status = state.groundStatuses[ecosystem.name];
    const overall = status?.overall || '—';
    return `
      <tr data-ground="${escapeHtml(ecosystem.name)}">
        <td><div class="ground-table-name"><span class="ground-table-icon">${icon('ground-flask')}</span><span>${escapeHtml(ecosystem.name)}</span></div></td>
        <td><div class="ground-chips">${groundChips(ecosystem)}</div></td>
        <td><span class="status-pill ${statusTone(overall)}">${escapeHtml(overall)}</span></td>
        <td class="ground-table-arrow">${icon('arrow')}</td>
      </tr>`;
  }

  function groundExpansion(ecosystem) {
    const status = state.groundStatuses[ecosystem.name];
    const components = status?.components || [];
    const rows = components.length
      ? components.map((component) => `
          <tr>
            <td>${escapeHtml(component.name || '—')}</td>
            <td>${escapeHtml(component.kind || '—')}</td>
            <td><span class="status-pill ${statusTone(component.status || component.state)}">${escapeHtml(component.status || component.state || '—')}</span></td>
            <td>${escapeHtml(component.health || '—')}</td>
          </tr>`).join('')
      : '<tr><td colspan="4"><div class="empty-inline">No components reported yet.</div></td></tr>';
    return `<tr class="ground-expansion-row"><td colspan="4"><div class="ground-expansion">
      <div class="ground-expansion-head"><span>Components</span><span>${escapeHtml(status?.overall || '—')} · ${escapeHtml(status?.elapsed || '—')}</span></div>
      <table class="ground-expansion-table"><thead><tr><th>Component</th><th>Kind</th><th>Status</th><th>Health</th></tr></thead><tbody>${rows}</tbody></table>
    </div></td></tr>`;
  }

  function renderGroundLists() {
    const runningBody = $('runningGroundsBody');
    if (!runningBody) return;
    const running = state.ecosystems.filter((ecosystem) => {
      const overall = state.groundStatuses[ecosystem.name]?.overall;
      return ['UP', 'STARTING', 'PENDING', 'STOPPING', 'RUNNING', 'FAILED'].includes(overall);
    });
    runningBody.innerHTML = running.length
      ? running.map((ecosystem) => groundRow(ecosystem) + (state.expandedGrounds.has(ecosystem.name) ? groundExpansion(ecosystem) : '')).join('')
      : '<tr><td colspan="4"><div class="empty-inline">No running grounds.</div></td></tr>';
    setText('runningCount', running.length ? `${running.length} running` : '—');
    renderGroundTabs();
  }

  async function refreshGroundStatuses() {
    if (PAGE !== 'ground' || !state.ecosystems.length) return;
    const entries = await Promise.all(state.ecosystems.map(async (ecosystem) => {
      try {
        return [ecosystem.name, await api(`${ORCHESTRATOR_API}/${encodeURIComponent(ecosystem.name)}/status`)];
      } catch {
        return [ecosystem.name, null];
      }
    }));
    state.groundStatuses = Object.fromEntries(entries);
    renderGroundLists();
  }

  function showGroundsList() {
    const list = $('groundsListView');
    const detail = $('groundDetailView');
    if (list) list.hidden = false;
    if (detail) detail.hidden = true;
    renderGroundTabs();
  }

  function showGroundDetail() {
    state.groundSelected = true;
    const list = $('groundsListView');
    const detail = $('groundDetailView');
    if (list) list.hidden = true;
    if (detail) detail.hidden = false;
    renderGroundTabs();
  }

  function renderEcosystemSelector() {
    renderEcosystemContext();
    const select = $('ecosystemSelect');
    if (!select) return;
    const names = state.ecosystems.map((item) => item.name);
    select.innerHTML = names.length
      ? names.map((name) => `<option value="${escapeHtml(name)}">${escapeHtml(name)}</option>`).join('')
      : `<option value="${escapeHtml(state.ecosystem)}">${escapeHtml(state.ecosystem)}</option>`;
    select.value = state.ecosystem;
    select.disabled = state.busy || state.phase === 'starting' || state.phase === 'stopping';
    renderEcosystemContext();
  }

  async function loadEcosystemInventory() {
    try {
      state.inventory = await api(`${ecosystemBase()}/definition`);
      state.hasRouter = (state.inventory.routers || []).length > 0;
    } catch (error) {
      state.inventory = null;
      state.hasRouter = false;
      console.warn('ecosystem inventory failed:', error.message);
    }
    renderEcosystemSelector();
    renderCatalog();
    renderStats();
  }

  async function loadEcosystems() {
    try {
      const ecosystems = await api('/launcher-api/api/ecosystems');
      const unique = new Map();
      (Array.isArray(ecosystems) ? ecosystems : []).forEach((item) => unique.set(item.name, item));
      state.ecosystems = [...unique.values()];
      const fromUrl = new URLSearchParams(window.location.search).get('ecosystem');
      const stored = window.localStorage.getItem(ECOSYSTEM_STORAGE);
      const names = state.ecosystems.map((item) => item.name);
      if (fromUrl && names.includes(fromUrl)) {
        state.ecosystem = fromUrl;
      } else if (stored && names.includes(stored)) {
        state.ecosystem = stored;
      } else if (!names.includes(state.ecosystem)) {
        state.ecosystem = names[0] || 'radar-selftesting';
      }
      state.launcherOnline = true;
    } catch (error) {
      state.ecosystems = [];
      state.launcherOnline = false;
      console.warn('ecosystem list failed:', error.message);
    }
    await loadEcosystemInventory();
    await refreshGroundStatuses();
    renderRunner();
    renderEcosystemSelector();
  }

  async function selectEcosystem(name) {
    if (!name) return;
    if (state.logComponent) closeLogs();
    if (state.busy || state.startPromise) {
      renderEcosystemSelector();
      return;
    }
    state.ecosystem = name;
    window.localStorage.setItem(ECOSYSTEM_STORAGE, name);
    state.lastResult = null;
    state.runError = null;
    state.status = null;
    const url = new URL(window.location.href);
    url.searchParams.set('ecosystem', name);
    window.history.replaceState({}, '', url);
    await loadEcosystemInventory();
    await refreshStatus();
    state.groundStatuses[name] = state.status;
    showGroundDetail();
    renderAll();
    if (!state.hasRouter) {
      toast(`${name} has no router; database and other non-GraphQL feature steps remain available.`, 'ok');
    }
  }

  async function loadRunner() {
    try {
      const features = await api(`${RUNNER}/features`);
      state.runnerOnline = Array.isArray(features);
    } catch {
      state.runnerOnline = false;
    }
    renderRunner();
  }

  async function loadCatalog() {
    try {
      let catalog;
      try {
        catalog = await api(`${RUNNER}/catalog`);
      } catch {
        const features = await api(`${RUNNER}/features`);
        catalog = (features || []).map((feature) => ({ feature, name: feature, scenarios: [] }));
      }
      state.catalog = Array.isArray(catalog) ? catalog : [];
      state.catalogError = null;
      state.runnerOnline = true;
    } catch (error) {
      state.catalog = [];
      state.catalogError = error.message;
      state.runnerOnline = false;
    }
    renderRunner();
    renderCatalog();
    renderStats();
  }

  async function refreshStatus() {
    try {
      state.status = await api(`${orchestratorBase()}/status`);
      state.statusError = null;
      state.lastPoll = new Date();
    } catch (error) {
      state.status = null;
      state.statusError = error.message;
    }
    if (state.status) state.groundStatuses[state.ecosystem] = state.status;
    renderGroundLists();
    renderStatus();
    renderStats();
    renderRunState();
  }

  async function waitForOverall(target, timeoutMs) {
    const deadline = Date.now() + timeoutMs;
    while (Date.now() < deadline) {
      await sleep(1500);
      await refreshStatus();
      const overall = state.status?.overall;
      if (overall === target) return;
      if (overall === 'FAILED') {
        throw new Error(state.status?.message || 'Ecosystem start failed');
      }
    }
    throw new Error(`Timed out waiting for ecosystem to become ${target}`);
  }

  async function waitForStopped(timeoutMs) {
    const deadline = Date.now() + timeoutMs;
    while (Date.now() < deadline) {
      await sleep(1500);
      await refreshStatus();
      if (state.status?.overall === 'STOPPED') return;
    }
    throw new Error('Timed out waiting for ecosystem to stop');
  }

  async function attachTests() {
    try {
      await api(`${orchestratorBase()}/attachTests`, { method: 'POST' });
    } catch (error) {
      console.warn('attachTests failed:', error.message);
    }
  }

  async function startGround() {
    if (state.startPromise) return state.startPromise;
    state.startPromise = (async () => {
      state.phase = 'starting';
      renderStatus();
      renderRunState();
      renderResult();
      try {
        await api(`${ecosystemBase()}/createGround`, { method: 'POST' });
        await api(`${orchestratorBase()}/start?async=true`, { method: 'POST' });
        toast('Ecosystem start requested. Regenerating the ground and watching components…', 'ok');
        await waitForOverall('UP', START_TIMEOUT_MS);
        await attachTests();
        toast('Ecosystem is UP. Runner linked to the network.', 'ok');
        state.phase = 'idle';
      } catch (error) {
        state.phase = 'idle';
        toast(error.message, 'error');
        throw error;
      } finally {
        state.startPromise = null;
        await refreshStatus();
        renderAll();
      }
    })();
    return state.startPromise;
  }

  async function stopGround() {
    if (state.busy) {
      toast('A scenario is running. Wait for it to finish before stopping the ground.', 'error');
      return;
    }
    if (state.phase === 'stopping') return;
    state.phase = 'stopping';
    renderStatus();
    renderRunState();
    try {
      await api(`${orchestratorBase()}/stop`, { method: 'POST' });
      await waitForStopped(120000);
      toast('Ecosystem stopped.', 'ok');
    } catch (error) {
      toast(error.message, 'error');
    } finally {
      state.phase = 'idle';
      await refreshStatus();
      renderAll();
    }
  }

  async function ensureGround() {
    await refreshStatus();
    if (state.status?.overall !== 'UP') {
      throw new Error(`Ground ${state.ecosystem} is ${state.status?.overall || 'not running'}; start it in Ground first.`);
    }
  }

  async function runFeature(feature) {
    if (state.busy) return;
    if (state.status?.overall !== 'UP') {
      toast(`Start ${state.ecosystem} in Ground first, then run the feature.`, 'error');
      return;
    }
    state.busy = true;
    state.phase = 'preparing';
    state.activeFeature = feature;
    state.lastResult = null;
    state.runError = null;
    state.runStartedAt = Date.now();
    renderCatalog();
    renderRunState();
    renderResult();
    renderStatus();

    try {
      await ensureGround();
      await attachTests();
      state.phase = 'running';
      renderResult();
      renderRunState();
      const result = await api(`${RUNNER}/run?feature=${encodeURIComponent(feature)}`, { method: 'POST' });
      state.lastResult = result;
      state.phase = 'idle';
      state.busy = false;
      state.runStartedAt = null;
      toast(`${feature} · ${result.status}`, result.status === 'PASSED' ? 'ok' : 'error');
    } catch (error) {
      state.runError = error.message;
      state.phase = 'idle';
      state.busy = false;
      state.runStartedAt = null;
      toast(error.message, 'error');
    } finally {
      await refreshStatus();
      await loadRunner();
      renderCatalog();
      renderRunState();
      renderResult();
    }
  }

  function bind() {
    $('refreshBtn')?.addEventListener('click', async () => {
      await loadEcosystems();
      if (PAGE === 'features') {
        await Promise.allSettled([loadRunner(), loadCatalog(), refreshStatus()]);
        renderAll();
        toast('Status and catalog refreshed.', 'ok');
      } else {
        await refreshStatus();
        renderAll();
        toast('Ground status refreshed.', 'ok');
      }
    });
    $('ecosystemSelect')?.addEventListener('change', (event) => {
      selectEcosystem(event.target.value).catch((error) => toast(error.message, 'error'));
    });
    $('groundsTab')?.addEventListener('click', showGroundsList);
    $('groundDetailTab')?.addEventListener('click', () => { if (state.ecosystem) showGroundDetail(); });
    const chooseGround = (event) => {
      const row = event.target.closest('tr[data-ground]');
      if (!row?.dataset.ground) return;
      if (state.expandedGrounds.has(row.dataset.ground)) {
        state.expandedGrounds.delete(row.dataset.ground);
      } else {
        state.expandedGrounds.add(row.dataset.ground);
      }
      renderGroundLists();
    };
    $('runningGroundsBody')?.addEventListener('click', chooseGround);
    $('startGroundBtn')?.addEventListener('click', () => {
      startGround().catch(() => {});
    });
    $('stopGroundBtn')?.addEventListener('click', () => {
      stopGround().catch(() => {});
    });
    $('componentRows')?.addEventListener('click', (event) => {
      const row = event.target.closest('.component-row');
      if (row?.dataset.component) openLogs(row.dataset.component);
    });
    $('componentRows')?.addEventListener('keydown', (event) => {
      if (event.key !== 'Enter' && event.key !== ' ') return;
      const row = event.target.closest('.component-row');
      if (row?.dataset.component) {
        event.preventDefault();
        openLogs(row.dataset.component);
      }
    });
    $('logClose')?.addEventListener('click', closeLogs);
    $('logRefresh')?.addEventListener('click', () => loadLogs(true));
    $('logCopy')?.addEventListener('click', copyLogs);
    $('logTail')?.addEventListener('change', (event) => {
      state.logTail = Number(event.target.value) || 250;
      loadLogs(true);
    });
    $('logOverlay')?.addEventListener('click', (event) => {
      if (event.target === $('logOverlay')) closeLogs();
    });
    document.addEventListener('keydown', (event) => {
      if (event.key === 'Escape' && state.logComponent) closeLogs();
    });
    document.querySelectorAll('.nav-item[href^="#"]').forEach((link) => {
      link.addEventListener('click', (event) => {
        const target = document.querySelector(link.getAttribute('href'));
        if (target) {
          event.preventDefault();
          target.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
      });
    });
  }

  async function init() {
    bind();
    await loadEcosystems();
    await refreshStatus();
    if (PAGE === 'features') {
      await Promise.allSettled([loadRunner(), loadCatalog()]);
    }
    renderAll();
    const initialGround = new URLSearchParams(window.location.search).get('ecosystem');
    if (initialGround && state.ecosystems.some((ecosystem) => ecosystem.name === initialGround)) {
      showGroundDetail();
    } else {
      showGroundsList();
    }
    window.setInterval(() => {
      if (!document.hidden) refreshStatus();
    }, STATUS_INTERVAL_MS);
    if (PAGE === 'ground') {
      window.setInterval(() => {
        if (!document.hidden) refreshGroundStatuses();
      }, GROUNDS_INTERVAL_MS);
    }
    if (PAGE === 'features') {
      window.setInterval(() => {
        if (!document.hidden) loadRunner();
      }, RUNNER_INTERVAL_MS);
    }
  }

  init();
  loadProjectFilter();
})();
