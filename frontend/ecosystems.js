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

  const BASE = '/launcher-api/api/ecosystems';
  const ORCHESTRATOR_BASE = '/orchestrator-api/api/grounds';
  const state = {
    list: [],
    listError: null,
    query: '',
    projectFilter: '',
    projects: [],
    selected: null,
    inventory: null,
    detailError: null,
    status: null,
    statusError: null,
    phase: 'idle',
    startPromise: null,
    lastPoll: null,
  };

  const $ = (id) => document.getElementById(id);
  const icon = (name, extra = '') => `<svg class="icon ${extra}" aria-hidden="true"><use href="#i-${name}"/></svg>`;
  const escapeHtml = (value) => String(value ?? '')
    .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;').replaceAll("'", '&#39;');
  const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

  const TAG_LABELS = {
    databases: 'Databases',
    'graphql-servers': 'GraphQL servers',
    'http-rest-servers': 'HTTP servers',
    routers: 'Federation router',
    kafka: 'Kafka',
    'docker-services': 'Docker services',
  };

  function unitTag(unit) {
    return (unit.tags || [])[0] || unit.type || 'components';
  }

  function tagLabel(tag) {
    return TAG_LABELS[tag] || String(tag).replace(/-/g, ' ').replace(/^./, (char) => char.toUpperCase());
  }

  async function api(url, options = {}) {
    const response = await fetch(url, { cache: 'no-store', ...options, headers: { Accept: 'application/json', ...(options.headers || {}) } });
    const text = await response.text();
    let body = null;
    if (text) {
      try { body = JSON.parse(text); } catch { body = text; }
    }
    if (!response.ok) {
      const message = body && typeof body === 'object' ? body.error || body.message || JSON.stringify(body) : body || `HTTP ${response.status}`;
      throw new Error(message);
    }
    return body;
  }

  function statusTone(value) {
    const normalized = String(value || '').toUpperCase();
    if (['UP', 'PASSED', 'HEALTHY', 'ONLINE'].includes(normalized)) return 'ok';
    if (['STARTING', 'PENDING', 'STOPPING'].includes(normalized)) return 'warn';
    if (['FAILED', 'UNHEALTHY', 'ERROR', 'OFFLINE'].includes(normalized)) return 'error';
    return 'muted';
  }
  function pill(value, fallback = '—') {
    const label = value || fallback;
    return `<span class="status-pill ${statusTone(label)}">${escapeHtml(label)}</span>`;
  }
  function dot(tone) { return `<span class="status-dot ${tone}"></span>`; }
  function clock(iso) {
    if (!iso) return '—';
    const date = new Date(iso);
    return Number.isNaN(date.getTime()) ? '—' : date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
  }
  function toast(message, kind = '') {
    const el = $('toast');
    if (!el) return;
    el.textContent = message;
    el.className = `toast show ${kind}`;
    window.clearTimeout(toast.timer);
    toast.timer = window.setTimeout(() => { el.className = 'toast'; }, 4200);
  }
  function setText(id, value) { const el = $(id); if (el) el.textContent = value; }

  function showList() {
    $('listView').hidden = false;
    $('detailView').hidden = true;
    $('ecosystemsTab').classList.add('active');
    $('ecosystemDetailTab').classList.remove('active');
  }
  function showDetail() {
    $('listView').hidden = true;
    $('detailView').hidden = false;
    $('ecosystemsTab').classList.remove('active');
    $('ecosystemDetailTab').classList.add('active');
    $('ecosystemDetailTab').hidden = false;
    $('ecosystemDetailTab').textContent = state.selected || 'Ecosystem';
  }

  const COMPONENT_LABELS = {
    'graphql-mock-services': 'Mock',
    'docker-services': 'Docker',
    databases: 'DB',
    'graphql-servers': 'GraphQL',
    'http-rest-servers': 'HTTP',
    kafka: 'Kafka',
    routers: 'Router',
  };

  function componentChips(ecosystem) {
    const tags = ecosystem.tags || {};
    return Object.entries(tags)
      .filter(([, count]) => Number(count) > 0)
      .map(([key, count]) => `<span class="eco-component">${escapeHtml(COMPONENT_LABELS[key] || key)} <b>${Number(count)}</b></span>`)
      .join('') || '<span class="eco-component empty">—</span>';
  }

  function visibleList() {
    const query = state.query.trim().toLowerCase();
    return state.list.filter((ecosystem) => {
      if (state.projectFilter && ecosystem.projectId !== state.projectFilter) return false;
      return !query || ecosystem.name.toLowerCase().includes(query);
    });
  }

  async function loadProjectFilter() {
    try {
      const response = await fetch('/api/projects');
      if (!response.ok) return;
      state.projects = await response.json();
      const select = $('ecoProjectFilter');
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
        renderList();
      });
      renderList();
    } catch (error) {
      // Project filter is optional.
    }
  }

  function renderList() {
    const target = $('ecosystemList');
    if (!target) return;
    const visible = visibleList();
    setText('ecoCount', state.list.length
      ? `${visible.length}${state.query ? ' / ' + state.list.length : ''} ecosystem${visible.length === 1 ? '' : 's'}`
      : '—');
    if (state.listError) {
      target.innerHTML = `<tr><td colspan="3"><div class="eco-empty-state">${escapeHtml(state.listError)}</div></td></tr>`;
      return;
    }
    if (!state.list.length) {
      target.innerHTML = '<tr><td colspan="3"><div class="eco-empty-state">No ecosystems found under docker/ecosystems.</div></td></tr>';
      return;
    }
    if (!visible.length) {
      target.innerHTML = '<tr><td colspan="3"><div class="eco-empty-state">No ecosystems match this search.</div></td></tr>';
      return;
    }
    target.innerHTML = visible.map((ecosystem) => `
      <tr data-ecosystem="${escapeHtml(ecosystem.name)}">
        <td>
          <div class="eco-table-name"><span class="eco-table-icon">${icon('ecosystem-globe')}</span><span class="project-badge">${escapeHtml(ecosystem.projectId || 'radar-project')}</span><span>${escapeHtml(ecosystem.name)}</span></div>
        </td>
        <td><div class="eco-components">${componentChips(ecosystem)}</div></td>
        <td class="eco-table-arrow">${icon('arrow')}</td>
      </tr>`).join('');
    target.querySelectorAll('tr[data-ecosystem]').forEach((row) => {
      row.addEventListener('click', () => openEcosystem(row.dataset.ecosystem));
    });
  }

  async function loadList() {
    try {
      state.list = await api(BASE);
      state.listError = null;
      setControl(true);
    } catch (error) {
      state.list = [];
      state.listError = error.message;
      setControl(false);
    }
    renderList();
  }

  function setControl(online) {
    const dotEl = $('controlDot');
    if (dotEl) dotEl.className = `runner-dot ${online ? 'online' : 'offline'}`;
    setText('controlStatus', online ? 'Online' : 'Offline');
  }

  async function openEcosystem(name) {
    state.selected = name;
    state.inventory = null;
    state.detailError = null;
    state.status = null;
    const url = new URL(window.location.href);
    url.searchParams.set('ecosystem', name);
    window.history.replaceState({}, '', url);
    setText('ecoDetailTitle', name);
    setText('ecosystemDetailTab', name);
    $('componentSections').innerHTML = '<div class="panel loading-panel">Loading ecosystem inventory…</div>';
    showDetail();
    window.scrollTo({ top: 0, behavior: 'smooth' });
    try {
      await Promise.all([loadInventory(name), refreshStatus()]);
    } catch (error) {
      state.detailError = error.message;
    }
    renderDetail();
  }

  async function loadInventory(name) {
    try {
      state.inventory = await api(`${BASE}/${encodeURIComponent(name)}/definition`);
      state.detailError = null;
    } catch (error) {
      state.inventory = null;
      state.detailError = error.message;
    }
    return state.inventory;
  }

  async function refreshStatus() {
    if (!state.selected) return;
    try {
      state.status = await api(`${ORCHESTRATOR_BASE}/${encodeURIComponent(state.selected)}/status`);
      state.statusError = null;
      state.lastPoll = new Date();
    } catch (error) {
      state.status = null;
      state.statusError = error.message;
    }
    renderDetail();
  }

  function ecosystemCounts(inventory) {
    const labels = {
      'postgresql-database': 'DB',
      'graphql-server': 'GraphQL',
      'http-rest-server': 'HTTP',
      router: 'Router',
      kafka: 'Kafka',
      'docker-service': 'Docker',
      'graphql-mock-service': 'Mock',
    };
    const counts = new Map();
    for (const unit of inventory?.units || []) {
      const label = labels[unit.type] || unit.type;
      counts.set(label, (counts.get(label) || 0) + 1);
    }
    return [...counts.entries()];
  }

  function renderDetail() {
    if (!state.selected) return;
    const inventory = state.inventory;
    const status = state.status;
    const overall = status?.overall || (state.statusError ? 'OFFLINE' : '—');
    const components = status?.components || [];
    const total = components.length;
    const up = components.filter((component) => component.status === 'UP').length;
    const pct = total ? Math.round((up / total) * 100) : 0;

    setText('ecoDetailTitle', state.selected);
    setText('detailDescription', 'Components and descriptions for this ecosystem.');
    const countsEl = $('detailCounts');
    if (countsEl) countsEl.innerHTML = inventory ? ecosystemCounts(inventory).map(([label, value]) => `<span><b>${value}</b> ${label}</span>`).join('') : '';

    const badge = $('detailBadge');
    if (badge) { badge.className = `status-pill ${statusTone(overall)}`; badge.textContent = overall; }
    setText('detailStarted', clock(status?.startedAt));
    setText('detailElapsed', status?.elapsed || '—');
    setText('detailUpIn', status?.upIn || '—');
    setText('detailComponents', total ? `${up} / ${total}` : '—');
    setText('detailProgressText', total ? `${up} / ${total} components ready` : 'waiting for status');
    setText('detailProgressPct', `${pct}%`);
    setText('detailUpdated', state.lastPoll ? `updated ${clock(state.lastPoll.toISOString())}` : '—');
    const bar = $('detailProgressBar');
    if (bar) { bar.style.width = `${pct}%`; bar.className = `progress-fill ${up === total && total > 0 ? 'is-done' : ''}`; }

    const editLink = $('editEcosystemBtn');
    if (editLink) editLink.href = `/ecosystem-edit.html?ecosystem=${encodeURIComponent(state.selected)}`;
    renderComponents(inventory, status);
  }

  function renderComponents(inventory, status) {
    const target = $('componentSections');
    if (!target) return;
    if (state.detailError) {
      target.innerHTML = `<div class="panel loading-panel">${escapeHtml(state.detailError)}</div>`;
      return;
    }
    if (!inventory) {
      target.innerHTML = '<div class="panel loading-panel">Loading ecosystem inventory…</div>';
      return;
    }
    const units = inventory.units || [];
    if (!units.length) {
      target.innerHTML = '<div class="panel loading-panel">No components defined in this ecosystem.</div>';
      return;
    }
    const groups = new Map();
    for (const unit of units) {
      const tag = unitTag(unit);
      if (!groups.has(tag)) groups.set(tag, []);
      groups.get(tag).push(unit);
    }
    target.innerHTML = [...groups.entries()].map(([tag, items]) => `
        <section class="component-section">
          <div class="section-head">
            <div class="section-title"><h3>${escapeHtml(tagLabel(tag))}</h3></div>
            <span class="section-count">${items.length}</span>
          </div>
          <div class="component-grid">${items.map((unit) => renderUnit(unit, tag, status)).join('')}</div>
        </section>`).join('');
  }

  function renderUnit(unit, tag, status) {
    return `
      <article class="component-card">
        <div class="component-card-head">
          <span class="comp-type-icon">${icon('gear')}</span>
          <div class="component-card-copy">
            <h4 title="${escapeHtml(unit.name)}">${escapeHtml(unit.name)}</h4>
            <div class="component-type">${escapeHtml(tagLabel(tag))}</div>
          </div>
        </div>
        <p class="component-description">${escapeHtml(unit.description || 'No description.')}</p>
      </article>`;
  }

  function prop(label, value, truncate = false) {
    return `<div class="prop"><span class="prop-label">${escapeHtml(label)}</span><span class="prop-value" ${truncate ? `title="${escapeHtml(value)}"` : ''}>${escapeHtml(value ?? '—')}</span></div>`;
  }

  async function waitForOverall(target, timeoutMs) {
    const deadline = Date.now() + timeoutMs;
    while (Date.now() < deadline) {
      await sleep(1500);
      await refreshStatus();
      const overall = state.status?.overall;
      if (overall === target) return;
      if (overall === 'FAILED') throw new Error(state.status?.message || 'Ecosystem start failed');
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
    try { await api(`${ORCHESTRATOR_BASE}/${encodeURIComponent(state.selected)}/attachTests`, { method: 'POST' }); } catch (error) { console.warn(error.message); }
  }

  async function startEcosystem() {
    if (!state.selected || state.startPromise) return state.startPromise;
    state.startPromise = (async () => {
      state.phase = 'starting';
      renderDetail();
      try {
        await api(`${BASE}/${encodeURIComponent(state.selected)}/createGround`, { method: 'POST' });
        await api(`${ORCHESTRATOR_BASE}/${encodeURIComponent(state.selected)}/start?async=true`, { method: 'POST' });
        toast('Ecosystem start requested. Recreating the ground…', 'ok');
        await waitForOverall('UP', 15 * 60 * 1000);
        await attachTests();
        state.phase = 'idle';
        toast('Ecosystem is UP. Ground recreated and components healthy.', 'ok');
      } catch (error) {
        state.phase = 'idle';
        toast(error.message, 'error');
      } finally {
        state.startPromise = null;
        await refreshStatus();
        renderDetail();
      }
    })();
    return state.startPromise;
  }

  async function stopEcosystem() {
    if (!state.selected || state.phase === 'stopping') return;
    if (state.startPromise) {
      toast('Wait for the ecosystem start to finish.', 'error');
      return;
    }
    state.phase = 'stopping';
    renderDetail();
    try {
      await api(`${ORCHESTRATOR_BASE}/${encodeURIComponent(state.selected)}/stop`, { method: 'POST' });
      await waitForStopped(120000);
      toast('Ecosystem stopped.', 'ok');
    } catch (error) {
      toast(error.message, 'error');
    } finally {
      state.phase = 'idle';
      await refreshStatus();
      renderDetail();
    }
  }

  function closeDetail() {
    state.selected = null;
    state.inventory = null;
    state.status = null;
    $('ecosystemDetailTab').hidden = true;
    const url = new URL(window.location.href);
    url.searchParams.delete('ecosystem');
    window.history.replaceState({}, '', url);
    showList();
  }

  function bind() {
    $('refreshBtn')?.addEventListener('click', async () => {
      if (state.selected) {
        await loadInventory(state.selected);
        await refreshStatus();
        toast('Ecosystem refreshed.', 'ok');
      } else {
        await loadList();
        toast('Ecosystem list refreshed.', 'ok');
      }
    });
    $('refreshListBtn')?.addEventListener('click', loadList);
    $('ecoSearch')?.addEventListener('input', (event) => {
      state.query = event.target.value;
      renderList();
    });
    $('ecosystemsTab')?.addEventListener('click', () => showList());
    $('ecosystemDetailTab')?.addEventListener('click', () => {
      if (state.selected) showDetail();
    });
    window.addEventListener('popstate', () => {
      const selected = new URLSearchParams(window.location.search).get('ecosystem');
      if (selected) openEcosystem(selected); else closeDetail();
    });
  }

  async function init() {
    bind();
    await loadProjectFilter();
    await loadList();
    const selected = new URLSearchParams(window.location.search).get('ecosystem');
    if (selected) await openEcosystem(selected);
    window.setInterval(() => {
      if (!document.hidden && state.selected) refreshStatus();
    }, 3000);
  }

  init();
})();
