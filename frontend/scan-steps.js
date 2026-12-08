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

  const API = '/hub-api/extensions/steps/catalog.json';
  const state = { steps: [], query: '', group: 'all', online: false };

  const GROUPS = {
    graphql: {
      label: 'GraphQL',
      icon: 'route',
      description: 'Operations and response assertions executed against the federation router.',
    },
    database: {
      label: 'Database',
      icon: 'database',
      description: 'Seed a PostgreSQL table inside the running ground.',
    },
    kafka: {
      label: 'Kafka',
      icon: 'kafka',
      description: 'Publish a resource message to a ground Kafka topic.',
    },
    json: {
      label: 'JSON',
      icon: 'layers',
      description: 'General JSON assertions over the recorded response body.',
    },
    xml: {
      label: 'XML',
      icon: 'layers',
      description: 'General XML assertions over the recorded response body.',
    },
    chromium: {
      label: 'Chromium',
      icon: 'cube',
      description: 'Open HTML pages in headless Chromium and verify the rendered page.',
    },
  };
  const TYPE_ICONS = { mutation: 'play', query: 'search', assertion: 'check', database: 'database', sql: 'database', http: 'route', kafka: 'kafka' };
  const TYPE_EXPLAIN = {
    mutation: 'Writes data through a GraphQL mutation.',
    query: 'Reads data through a GraphQL query.',
    assertion: 'Checks the latest response without sending a new request.',
    database: 'Seeds ground PostgreSQL state before the scenario reads it.',
    sql: 'Executes SQL against the ground PostgreSQL database.',
    http: 'Calls a mock HTTP/REST endpoint and checks the response.',
    kafka: 'Emits an event to exercise asynchronous service flows.',
  };

  const $ = (id) => document.getElementById(id);
  const icon = (name, extra = '') => `<svg class="icon ${extra}" aria-hidden="true"><use href="#i-${name}"/></svg>`;
  const escapeHtml = (value) => String(value ?? '')
    .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;').replaceAll("'", '&#39;');
  const setText = (id, value) => { const el = $(id); if (el) el.textContent = value; };

  async function api(url) {
    const response = await fetch(url, { cache: 'no-store', headers: { Accept: 'application/json' } });
    const text = await response.text();
    let body = null;
    if (text) { try { body = JSON.parse(text); } catch { body = text; } }
    if (!response.ok) throw new Error(body && typeof body === 'object' ? body.error || JSON.stringify(body) : body || `HTTP ${response.status}`);
    return body;
  }

  function toast(message, kind = '') {
    const el = $('toast');
    if (!el) return;
    el.textContent = message;
    el.className = `toast show ${kind}`;
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => { el.className = 'toast'; }, 3200);
  }

  function highlightTemplate(template) {
    return escapeHtml(template).replace(/\{([^}]+)\}/g, '<span class="ph">{$1}</span>');
  }
  async function loadSteps() {
    try {
      const data = await api(API);
      state.steps = Array.isArray(data?.steps) ? data.steps : [];
      state.online = true;
    } catch (error) {
      state.steps = [];
      state.online = false;
      state.error = error.message;
    }
    render();
  }

  function groupNames() {
    return [...new Set(state.steps.map((step) => step.group).filter(Boolean))];
  }

  function matches(step) {
    if (state.group !== 'all' && step.group !== state.group) return false;
    const q = state.query.trim().toLowerCase();
    if (!q) return true;
    const haystack = [
      step.name,
      step.type,
      step.group,
      step.description,
      ...(step.stepDefinition || []),
      ...(step.parameters || []).flatMap((param) => [param.name, param.description]),
    ].join(' ').toLowerCase();
    return haystack.includes(q);
  }

  function render() {
    const steps = state.steps;
    const groups = groupNames();
    const templates = steps.reduce((sum, step) => sum + (step.stepDefinition || []).length, 0);
    const params = new Set(steps.flatMap((step) => (step.parameters || []).map((param) => param.name)));
    setText('statSteps', steps.length);
    setText('statGroups', groups.length);
    setText('statGroupsSub', groups.length ? groups.join(' · ') : 'waiting for runner');
    setText('statTemplates', templates);
    setText('statParams', params.size);
    setText('sidebarGroups', groups.length || '—');
    setText('sidebarSteps', steps.length || '—');

    const dot = $('runnerDot');
    if (dot) dot.className = `runner-dot ${state.online ? 'online' : 'offline'}`;
    setText('runnerStatus', state.online ? 'Online' : 'Offline');

    renderFilters(groups);
    renderGroups();
  }

  function renderFilters(groups) {
    const target = $('groupFilters');
    if (!target) return;
    const counts = new Map(groups.map((group) => [group, state.steps.filter((step) => step.group === group).length]));
    const tabs = [{ key: 'all', label: 'All', count: state.steps.length }]
      .concat(groups.map((group) => ({ key: group, label: GROUPS[group]?.label || group, count: counts.get(group) })));
    target.innerHTML = tabs.map((tab) => `
      <button class="filter-tab ${state.group === tab.key ? 'active' : ''}" type="button" data-group="${escapeHtml(tab.key)}">
        ${escapeHtml(tab.label)}<b>${tab.count}</b>
      </button>`).join('');
    target.querySelectorAll('.filter-tab').forEach((button) => {
      button.addEventListener('click', () => { state.group = button.dataset.group; render(); });
    });
  }

  function renderGroups() {
    const target = $('stepGroups');
    if (!target) return;
    if (!state.online) {
      target.innerHTML = `<div class="step-empty">${escapeHtml(state.error || 'Step library is unavailable.')}</div>`;
      return;
    }
    const visible = state.steps.filter(matches);
    setText('visibleCount', `${visible.length} step${visible.length === 1 ? '' : 's'}`);
    if (!visible.length) {
      target.innerHTML = '<div class="step-empty">No steps match the current filter.</div>';
      return;
    }
    const order = ['graphql', 'database', 'kafka', ...groupNames().filter((name) => !['graphql', 'database', 'kafka'].includes(name))];
    target.innerHTML = order.map((group) => {
      const groupSteps = visible.filter((step) => step.group === group);
      if (!groupSteps.length) return '';
      const meta = GROUPS[group] || { label: group, icon: 'layers', description: 'Available scenario steps.' };
      return `
        <section class="step-group">
          <div class="group-head">
            <div class="group-copy">
              <h2>${escapeHtml(meta.label)}</h2>
            </div>
            <span class="group-count">${groupSteps.length} step${groupSteps.length === 1 ? '' : 's'}</span>
          </div>
          <div class="step-grid">${groupSteps.map(renderStep).join('')}</div>
        </section>`;
    }).join('');
    target.querySelectorAll('.step-card[data-step]').forEach((card) => {
      const openPreview = () => {
        window.location.href = `/step-view.html?step=${encodeURIComponent(card.dataset.step)}&group=${encodeURIComponent(card.dataset.group)}`;
      };
      card.addEventListener('click', openPreview);
      card.addEventListener('keydown', (event) => {
        if (event.key !== 'Enter' && event.key !== ' ') return;
        event.preventDefault();
        openPreview();
      });
    });
  }

  function renderStep(step) {
    const type = step.type || 'step';
    return `
      <article class="step-card" data-step="${escapeHtml(step.name)}" data-group="${escapeHtml(step.group)}" tabindex="0" role="link" aria-label="Preview ${escapeHtml(step.name)}">
        <div class="step-card-head">
          <span class="step-caret" aria-hidden="true"></span>
          <div class="step-head-copy">
            <h3 title="${escapeHtml(step.name)}">${escapeHtml(step.name)}</h3>
          </div>
          <span class="type-pill ${escapeHtml(type)}">${escapeHtml(type)}</span>
        </div>
      </article>`;
  }

  async function copyTemplate(text) {
    try {
      await navigator.clipboard.writeText(text);
      toast('Step template copied.', 'ok');
    } catch {
      const area = document.createElement('textarea');
      area.value = text;
      area.style.position = 'fixed';
      area.style.opacity = '0';
      document.body.append(area);
      area.select();
      document.execCommand('copy');
      area.remove();
      toast('Step template copied.', 'ok');
    }
  }

  function bind() {
    $('searchInput')?.addEventListener('input', (event) => {
      state.query = event.target.value;
      renderGroups();
    });
    $('refreshBtn')?.addEventListener('click', async () => {
      await loadSteps();
      toast('Step library refreshed.', 'ok');
    });
  }

  bind();
  loadSteps();
})();
