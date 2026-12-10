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
  const project = params.get('project') || '';
  const draft = params.get('draft') || '';
  const page = document.body.dataset.page;
  const root = document.getElementById('editorProjectTree');
  if (!root || !project) return;

  const escapeHtml = (value) => String(value ?? '').replace(/[&<>"']/g, (char) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  }[char]));
  const ownerOf = (path) => String(path || '').split('/')[0];
  const basename = (path) => String(path || '').split('/').pop() || 'file';
  const draftParam = draft ? `&draft=${encodeURIComponent(draft)}` : '';

  const icons = {
    folder: '<path d="M2.5 5.5h4l1.4 1.5h5.6v7h-11z"/>',
    plan: '<path d="M5 2.7h4.6l2.9 2.9v7.7H5z"/><path d="M9.4 2.7v3.1h3.1M7.2 9h3M7.2 11.2h3"/>',
    feature: '<path d="M8 2.2l1.7 4.1L14 8l-4.3 1.7L8 13.8 6.3 9.7 2 8l4.3-1.7z"/>',
    ecosystem: '<path d="M8 2.3l5.1 2.9v5.7L8 13.8l-5.1-2.9V5.2z"/><path d="M2.9 5.2 8 8.1l5.1-2.9M8 8.1v5.7"/>',
  };

  const icon = (name) => `<svg class="editor-tree-icon" viewBox="0 0 16 16" aria-hidden="true">${icons[name]}</svg>`;
  const chevron = () => '<svg class="editor-tree-chevron" viewBox="0 0 16 16" aria-hidden="true"><path d="M3.5 5.8 8 10.3l4.5-4.5"/></svg>';

  function projectHref() {
    return `/project.html?project=${encodeURIComponent(project)}${draft ? `&draft=${encodeURIComponent(draft)}#draft` : ''}`;
  }

  function featureHref(path) {
    return `/feature-edit.html?feature=${encodeURIComponent(path)}&project=${encodeURIComponent(project)}${draftParam}`;
  }

  function planHref(path) {
    return `/plan-edit.html?plan=${encodeURIComponent(path)}&project=${encodeURIComponent(project)}${draftParam}`;
  }

  function ecosystemHref(name) {
    return `/ecosystem-edit.html?ecosystem=${encodeURIComponent(name)}&workspace=${encodeURIComponent(project)}&project=${encodeURIComponent(project)}${draftParam}`;
  }

  function item(label, href, current, title) {
    return `<a class="project-tree-item editor-tree-file${current ? ' is-current' : ''}" href="${escapeHtml(href)}"${current ? ' aria-current="page"' : ''} title="${escapeHtml(title || label)}"><span class="editor-tree-file-name">${escapeHtml(label)}</span></a>`;
  }

  function group(title, iconName, items, empty) {
    return `<div class="editor-tree-node editor-tree-group" data-tree-node>
      <div class="editor-tree-section">
        <button class="editor-tree-toggle" type="button" data-tree-toggle aria-expanded="true" aria-label="Toggle ${escapeHtml(title)}">${chevron()}</button>
        ${icon(iconName)}
        <span>${escapeHtml(title)}</span>
        <span class="editor-tree-count">${items.length}</span>
      </div>
      <div class="editor-tree-children"><div class="editor-tree-children-inner">${items.length ? items.join('') : `<div class="editor-tree-empty">${escapeHtml(empty)}</div>`}</div></div>
    </div>`;
  }

  function loading() {
    return `<div class="editor-tree-node editor-tree-project-node" data-tree-node>
      <div class="editor-tree-project-row">
        <span class="editor-tree-toggle-spacer" aria-hidden="true"></span>
        <a class="project-tree-item project-tree-project is-current" href="${escapeHtml(projectHref())}" title="${escapeHtml(project)}">${icon('folder')}<span class="editor-tree-project-name">${escapeHtml(project)}</span></a>
      </div>
      <div class="editor-tree-children"><div class="editor-tree-children-inner"><div class="editor-tree-loading">Loading project files…</div></div></div>
    </div>`;
  }

  function bindToggles() {
    root.querySelectorAll('[data-tree-toggle]').forEach((button) => {
      button.addEventListener('click', (event) => {
        event.preventDefault();
        event.stopPropagation();
        const node = button.closest('[data-tree-node]');
        if (!node) return;
        const collapsed = node.classList.toggle('is-collapsed');
        button.setAttribute('aria-expanded', String(!collapsed));
      });
    });
  }

  async function load() {
    root.innerHTML = loading();
    bindToggles();
    const [featuresResult, plansResult, ecosystemsResult] = await Promise.allSettled([
      fetch('/tests-api/api/feature/catalog', { cache: 'no-store' }).then((response) => response.ok ? response.json() : []),
      fetch('/tests-api/api/feature/plan/plans', { cache: 'no-store' }).then((response) => response.ok ? response.json() : []),
      fetch('/launcher-api/api/ecosystems', { cache: 'no-store' }).then((response) => response.ok ? response.json() : []),
    ]);

    const features = (featuresResult.status === 'fulfilled' && Array.isArray(featuresResult.value) ? featuresResult.value : [])
      .map((item) => typeof item === 'string' ? { feature: item } : item)
      .filter((item) => item && ownerOf(item.feature) === project)
      .sort((a, b) => String(a.feature).localeCompare(String(b.feature)));

    const plans = (plansResult.status === 'fulfilled' && Array.isArray(plansResult.value) ? plansResult.value : [])
      .map((plan) => ({ info: plan, path: plan.path || plan.plan || '' }))
      .filter((plan) => plan.path && (plan.info.projectId || ownerOf(plan.path)) === project)
      .sort((a, b) => String(a.path).localeCompare(String(b.path)));

    const ecosystems = (ecosystemsResult.status === 'fulfilled' && Array.isArray(ecosystemsResult.value) ? ecosystemsResult.value : [])
      .filter((ecosystem) => ecosystem.projectId === project)
      .sort((a, b) => String(a.name).localeCompare(String(b.name)));

    const currentFeature = params.get('feature') || '';
    const currentPlan = params.get('plan') || '';
    const currentEcosystem = params.get('ecosystem') || '';

    const featureItems = features.map((entry) => item(basename(entry.feature), featureHref(entry.feature), page === 'feature-edit' && currentFeature === entry.feature, entry.feature));
    const planItems = plans.map((entry) => item(basename(entry.path), planHref(entry.path), page === 'plan-edit' && currentPlan === entry.path, entry.path));
    const ecosystemItems = ecosystems.map((entry) => item(entry.name, ecosystemHref(entry.name), page === 'ecosystem-edit' && currentEcosystem === entry.name, entry.name));

    const actions = `<a class="project-tree-item editor-tree-action" href="/project-settings.html?project=${encodeURIComponent(project)}"><span>Settings</span></a><a class="project-tree-item editor-tree-action" href="/project-cicd.html?project=${encodeURIComponent(project)}"><span>CI/CD</span></a>`;

    const groups = `${group('Plans', 'plan', planItems, 'No plans')}
      ${group('Features', 'feature', featureItems, 'No features')}
      ${group('Ecosystems', 'ecosystem', ecosystemItems, 'No ecosystems')}`;
    const projectToggle = `<button class="editor-tree-toggle" type="button" data-tree-toggle aria-expanded="true" aria-label="Toggle project actions">${chevron()}</button>`;
    root.innerHTML = `<div class="editor-tree-node editor-tree-project-node" data-tree-node>
      <div class="editor-tree-project-row">
        ${projectToggle}
        <a class="project-tree-item project-tree-project is-current" href="${escapeHtml(projectHref())}" title="${escapeHtml(project)}">${icon('folder')}<span class="editor-tree-project-name">${escapeHtml(project)}</span></a>
      </div>
      <div class="editor-tree-children"><div class="editor-tree-children-inner"><div class="editor-tree-actions">${actions}</div></div></div>
    </div>${groups}`;
    bindToggles();
  }

  load();
})();
