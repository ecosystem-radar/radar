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
  const API = '/hub-api/extensions/units/catalog.json';
  const state = { units: [], query: '' };
  const $ = (id) => document.getElementById(id);
  const escapeHtml = (value) => String(value ?? '').replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;').replaceAll('"', '&quot;').replaceAll("'", '&#39;');
  const icon = (name) => `<svg class="icon" aria-hidden="true"><use href="#i-${name}"/></svg>`;

  async function load() {
    try {
      const response = await fetch(API, { headers: { Accept: 'application/json' } });
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      const data = await response.json();
      state.units = (data.units || []).map((unit) => ({
        name: unit.name,
        type: unit.type,
        version: unit.version,
        description: `${unit.groundType || 'docker'} unit extension`,
        healthchecked: false,
      }));
    } catch (error) {
      $('unitList').innerHTML = `<div class="step-empty">${escapeHtml(error.message)}</div>`;
      return;
    }
    render();
  }

  function visible() {
    const query = state.query.trim().toLowerCase();
    return state.units.filter((unit) =>
      !query || `${unit.name} ${unit.type} ${unit.version} ${unit.description || ''}`.toLowerCase().includes(query));
  }

  function render() {
    const units = visible();
    $('unitCount').textContent = `${units.length} unit${units.length === 1 ? '' : 's'}`;
    if (!units.length) {
      $('unitList').innerHTML = '<div class="step-empty">No ecosystem units match.</div>';
      return;
    }
    $('unitList').innerHTML = `<section class="step-group"><div class="group-head"><span class="group-icon other">${icon('cube')}</span><div class="group-copy"><h2>Available units</h2><p>Ecosystem facility types available to project ecosystems.</p></div><span class="group-count">${units.length}</span></div><div class="step-grid">${units.map((unit) => `
      <article class="step-card" data-unit="${escapeHtml(unit.name)}" data-type="${escapeHtml(unit.type)}" data-version="${escapeHtml(unit.version)}" tabindex="0" role="link">
        <div class="step-card-head"><span class="type-icon database">${icon('cube')}</span><div class="step-head-copy"><h3>${escapeHtml(unit.type)} <small>v${escapeHtml(unit.version)}</small></h3></div><span class="type-pill">${unit.healthchecked ? 'healthchecked' : 'unit'}</span></div>
        <p class="step-description">${escapeHtml(unit.description || 'No description')}</p>
        <div class="step-foot"><span class="step-code">${escapeHtml(unit.name)} / description.yaml</span><span class="copy-btn">${icon('arrow')} Open</span></div>
      </article>`).join('')}</div></section>`;
    document.querySelectorAll('.step-card[data-unit]').forEach((card) => {
      const go = () => { window.location.href = `/eco-unit-view.html?unit=${encodeURIComponent(card.dataset.unit)}&type=${encodeURIComponent(card.dataset.type)}&version=${encodeURIComponent(card.dataset.version)}`; };
      card.addEventListener('click', go);
      card.addEventListener('keydown', (event) => { if (event.key === 'Enter' || event.key === ' ') { event.preventDefault(); go(); } });
    });
  }

  $('unitSearch')?.addEventListener('input', (event) => { state.query = event.target.value; render(); });
  load();
})();
