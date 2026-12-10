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
  const basename = (path) => String(path || '').split('/').pop() || 'file';
  const ownerOf = (path) => String(path || '').split('/')[0];
  const draftParam = draft ? `&draft=${encodeURIComponent(draft)}` : '';

  const icons = {
    folder: '<path d="M2.5 5.5h4l1.4 1.5h5.6v7h-11z"/>',
    plan: '<path d="M5 2.7h4.6l2.9 2.9v7.7H5z"/><path d="M9.4 2.7v3.1h3.1M7.2 9h3M7.2 11.2h3"/>',
    feature: '<path d="M8 2.2l1.7 4.1L14 8l-4.3 1.7L8 13.8 6.3 9.7 2 8l4.3-1.7z"/>',
    ecosystem: '<path d="M8 2.3l5.1 2.9v5.7L8 13.8l-5.1-2.9V5.2z"/><path d="M2.9 5.2 8 8.1l5.1-2.9M8 8.1v5.7"/>',
    file: '<path d="M4 1.5h5.2L12 4.3v10.2H4z"/><path d="M9 1.8v2.8h2.8"/>',
  };

  const icon = (name) => `<svg class="editor-tree-icon" viewBox="0 0 16 16" aria-hidden="true">${icons[name] || icons.file}</svg>`;
  const chevron = () => '<svg class="editor-tree-chevron" viewBox="0 0 16 16" aria-hidden="true"><path d="M3.5 5.8 8 10.3l4.5-4.5"/></svg>';

  const formatSize = (size) => {
    const bytes = Number(size);
    if (!Number.isFinite(bytes) || bytes < 0) return '';
    if (bytes < 1024) return `${bytes} B`;
    return `${(bytes / 1024).toFixed(1)} KB`;
  };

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

  function resourceHref(scope, path, ecosystem) {
    const ecosystemParam = ecosystem ? `&ecosystem=${encodeURIComponent(ecosystem)}` : '';
    return `/resource-edit.html?project=${encodeURIComponent(project)}&scope=${encodeURIComponent(scope)}&path=${encodeURIComponent(path)}${ecosystemParam}`;
  }

  function projectHeader() {
    return `<div class="editor-tree-node editor-tree-project-node" data-tree-node>
      <div class="editor-tree-project-row">
        <button class="editor-tree-toggle" type="button" data-tree-toggle aria-expanded="true" aria-label="Toggle project actions">${chevron()}</button>
        <a class="project-tree-item project-tree-project is-current" href="${escapeHtml(projectHref())}" title="${escapeHtml(project)}">${icon('folder')}<span class="editor-tree-project-name">${escapeHtml(project)}</span></a>
      </div>
      <div class="editor-tree-children"><div class="editor-tree-children-inner"><div class="editor-tree-actions">
        <a class="project-tree-item editor-tree-action" href="/project-settings.html?project=${encodeURIComponent(project)}"><span>Settings</span></a>
        <a class="project-tree-item editor-tree-action" href="/project-cicd.html?project=${encodeURIComponent(project)}"><span>CI/CD</span></a>
      </div></div></div>
    </div>`;
  }

  function emptyTree() {
    return { path: '', dirs: new Map(), files: [] };
  }

  function ensureDir(tree, path) {
    if (!path) return tree;
    const parts = path.split('/').filter(Boolean);
    let node = tree;
    let current = '';
    parts.forEach((part) => {
      current = current ? `${current}/${part}` : part;
      if (!node.dirs.has(part)) {
        node.dirs.set(part, { path: current, dirs: new Map(), files: [] });
      }
      node = node.dirs.get(part);
    });
    return node;
  }

  function addFile(tree, entry) {
    const node = ensureDir(tree, entry.path.split('/').slice(0, -1).join('/'));
    node.files.push(entry);
  }

  function findNode(tree, path) {
    if (!path) return tree;
    return path.split('/').filter(Boolean).reduce((node, part) => node?.dirs.get(part), tree);
  }

  function markResourceRoot(tree, path, scope, ecosystem) {
    const rootNode = findNode(tree, path);
    if (!rootNode) return;
    const walk = (node, relative) => {
      node.resourceScope = scope;
      node.resourceEcosystem = ecosystem || '';
      node.resourcePath = relative;
      node.canAdd = true;
      node.canDelete = Boolean(relative);
      node.dirs.forEach((child) => walk(child, relative ? `${relative}/${child.path.split('/').pop()}` : child.path.split('/').pop()));
    };
    walk(rootNode, '');
  }

  function countFiles(node) {
    let total = node.files.length;
    node.dirs.forEach((child) => { total += countFiles(child); });
    return total;
  }

  function fileRow(entry, depth) {
    const size = entry.size != null ? `<span class="editor-tree-file-meta">${escapeHtml(formatSize(entry.size))}</span>` : '';
    return `<a class="project-tree-item editor-tree-file${entry.current ? ' is-current' : ''}" style="--depth:${depth}" href="${escapeHtml(entry.href)}"${entry.current ? ' aria-current="page"' : ''} title="${escapeHtml(entry.title || entry.path)}">${icon(entry.icon)}<span class="editor-tree-file-name">${escapeHtml(basename(entry.path))}</span>${size}</a>`;
  }

  function folderNode(node, depth) {
    const children = renderChildren(node, depth + 1);
    const scope = node.resourceScope || '';
    const ecosystem = node.resourceEcosystem || '';
    const path = node.resourcePath || '';
    return `<div class="editor-tree-node editor-tree-folder" data-tree-node>
      <div class="editor-tree-folder-row" style="--depth:${depth}" data-folder-row data-folder-scope="${escapeHtml(scope)}" data-folder-ecosystem="${escapeHtml(ecosystem)}" data-folder-path="${escapeHtml(path)}" data-folder-can-add="${node.canAdd ? 'true' : 'false'}" data-folder-can-delete="${node.canDelete ? 'true' : 'false'}">
        <button class="editor-tree-toggle" type="button" data-tree-toggle aria-expanded="true" aria-label="Toggle ${escapeHtml(basename(node.path))}">${chevron()}</button>
        ${icon('folder')}
        <span class="editor-tree-folder-name">${escapeHtml(basename(node.path))}</span>
      </div>
      <div class="editor-tree-children"><div class="editor-tree-children-inner">${children}</div></div>
    </div>`;
  }

  function renderChildren(node, depth) {
    const dirs = [...node.dirs.values()].sort((a, b) => a.path.localeCompare(b.path));
    const files = node.files.slice().sort((a, b) => a.path.localeCompare(b.path));
    return dirs.map((dir) => folderNode(dir, depth)).join('') + files.map((file) => fileRow(file, depth)).join('');
  }

  function setupSidebarResizer() {
    const sidebar = root.closest('.sidebar');
    const shell = document.querySelector('.app-shell');
    if (!sidebar || !shell) return;
    const defaultWidth = 300;
    const minWidth = 220;
    const maxWidth = 460;
    const handle = document.createElement('div');
    handle.className = 'sidebar-resizer';
    handle.setAttribute('role', 'separator');
    handle.setAttribute('aria-orientation', 'vertical');
    handle.setAttribute('aria-label', 'Resize navigation');
    handle.tabIndex = 0;
    sidebar.appendChild(handle);

    const scale = () => {
      const bodyZoom = Number.parseFloat(getComputedStyle(document.body).zoom) || 1;
      const sidebarZoom = Number.parseFloat(getComputedStyle(sidebar).zoom) || 1;
      return bodyZoom * sidebarZoom;
    };
    const currentWidth = () => {
      const value = Number.parseFloat(getComputedStyle(shell).getPropertyValue('--sidebar-w'));
      return Number.isFinite(value) ? value : defaultWidth;
    };
    const applyWidth = (value) => {
      const width = Math.max(minWidth, Math.min(maxWidth, value));
      shell.style.setProperty('--sidebar-w', `${Math.round(width)}px`);
      return width;
    };
    const stored = Number.parseFloat(localStorage.getItem('radar.sidebar.width'));
    if (Number.isFinite(stored)) applyWidth(stored);

    let startX = 0;
    let startWidth = 0;
    const finish = () => {
      dragging = false;
      document.body.classList.remove('is-resizing');
      localStorage.setItem('radar.sidebar.width', String(Math.round(currentWidth())));
      window.removeEventListener('pointermove', move);
      window.removeEventListener('pointerup', finish);
    };
    const move = (event) => {
      if (!dragging) return;
      applyWidth(startWidth + ((event.clientX - startX) / scale()));
    };
    let dragging = false;
    handle.addEventListener('pointerdown', (event) => {
      event.preventDefault();
      dragging = true;
      startX = event.clientX;
      startWidth = currentWidth();
      document.body.classList.add('is-resizing');
      handle.setPointerCapture?.(event.pointerId);
      window.addEventListener('pointermove', move);
      window.addEventListener('pointerup', finish);
    });
    handle.addEventListener('dblclick', () => {
      applyWidth(defaultWidth);
      localStorage.setItem('radar.sidebar.width', String(defaultWidth));
    });
    handle.addEventListener('keydown', (event) => {
      if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return;
      event.preventDefault();
      applyWidth(currentWidth() + (event.key === 'ArrowRight' ? 12 : -12));
      localStorage.setItem('radar.sidebar.width', String(Math.round(currentWidth())));
    });
  }

  async function requestFolder(method, scope, ecosystem, path, name) {
    const folderPath = name ? (path ? `${path}/${name}` : name) : path;
    const target = scope === 'ecosystem'
      ? `/launcher-api/api/ecosystems/${encodeURIComponent(ecosystem)}/resources/folder`
      : '/tests-api/api/resources/folder';
    const url = scope === 'ecosystem'
      ? `${target}${method === 'DELETE' ? `?path=${encodeURIComponent(folderPath)}` : ''}`
      : `${target}${method === 'DELETE'
          ? `?projectId=${encodeURIComponent(project)}&path=${encodeURIComponent(folderPath)}`
          : ''}`;
    const options = { method, headers: { Accept: 'application/json' } };
    if (method === 'POST') {
      options.headers['Content-Type'] = 'application/json';
      options.body = JSON.stringify(scope === 'ecosystem'
        ? { path: folderPath }
        : { projectId: project, path: folderPath });
    }
    return fetch(url, options);
  }

  let folderMenu = null;

  function closeFolderMenu() {
    if (!folderMenu) return;
    folderMenu.hidden = true;
    folderMenu = null;
  }

  function openFolderMenu(event, row) {
    closeFolderMenu();
    const menu = document.createElement('div');
    menu.className = 'editor-tree-menu';
    const path = row.dataset.folderPath || '';
    const title = path ? path.split('/').pop() : 'resources';
    menu.innerHTML = `<div class="editor-tree-menu-head">${escapeHtml(title)}</div>`;
    if (row.dataset.folderCanAdd === 'true') {
      menu.insertAdjacentHTML('beforeend', '<button type="button" data-folder-action="create">Create folder</button>');
    }
    if (row.dataset.folderCanDelete === 'true') {
      menu.insertAdjacentHTML('beforeend', '<button type="button" data-folder-action="delete" class="is-danger">Delete folder</button>');
    }
    if (row.dataset.folderCanAdd !== 'true' && row.dataset.folderCanDelete !== 'true') {
      menu.insertAdjacentHTML('beforeend', '<div class="editor-tree-menu-note">Protected folder</div>');
    }
    menu.addEventListener('pointerdown', (mouseEvent) => mouseEvent.stopPropagation());
    menu.addEventListener('click', (clickEvent) => {
      const action = clickEvent.target.closest('[data-folder-action]')?.dataset.folderAction;
      if (!action) return;
      const data = {
        scope: row.dataset.folderScope,
        ecosystem: row.dataset.folderEcosystem,
        path: row.dataset.folderPath,
      };
      closeFolderMenu();
      if (action === 'create') createFolder(data);
      if (action === 'delete') removeFolder(data);
    });
    document.body.appendChild(menu);
    menu.hidden = false;
    const zoom = Number.parseFloat(getComputedStyle(document.body).zoom) || 1;
    const width = menu.offsetWidth / zoom;
    const height = menu.offsetHeight / zoom;
    const left = Math.max(8, Math.min(event.clientX / zoom, window.innerWidth / zoom - width - 8));
    const top = Math.max(8, Math.min(event.clientY / zoom, window.innerHeight / zoom - height - 8));
    menu.style.left = `${left}px`;
    menu.style.top = `${top}px`;
    folderMenu = menu;
  }

  async function createFolder(data) {
    const name = window.prompt(`New folder in ${data.path || 'resources'}:`, '');
    if (name == null) return;
    const trimmed = name.trim();
    if (!trimmed || !/^[A-Za-z0-9._-]+$/.test(trimmed)) {
      window.alert('Use letters, digits, dots, underscores or hyphens for the folder name.');
      return;
    }
    try {
      const response = await requestFolder('POST', data.scope, data.ecosystem, data.path, trimmed);
      if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
      await load();
    } catch (error) {
      window.alert(`Could not create folder: ${error.message}`);
    }
  }

  async function removeFolder(data) {
    if (!window.confirm(`Remove folder “${data.path}” and all files inside it?`)) return;
    try {
      const response = await requestFolder('DELETE', data.scope, data.ecosystem, data.path);
      if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
      await load();
    } catch (error) {
      window.alert(`Could not remove folder: ${error.message}`);
    }
  }

  function bindFolderMenus() {
    root.querySelectorAll('[data-folder-row]').forEach((row) => {
      row.addEventListener('click', (event) => {
        if (event.target.closest('[data-tree-toggle]')) return;
        openFolderMenu(event, row);
      });
    });
    document.addEventListener('pointerdown', (event) => {
      if (folderMenu && !folderMenu.contains(event.target)) closeFolderMenu();
    });
    document.addEventListener('keydown', (event) => {
      if (event.key === 'Escape') closeFolderMenu();
    });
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
    root.innerHTML = projectHeader() + '<div class="editor-tree-loading">Loading project files…</div>';
    bindToggles();

    const [featuresResult, plansResult, ecosystemsResult, resourcesResult] = await Promise.allSettled([
      fetch('/tests-api/api/feature/catalog', { cache: 'no-store' }).then((response) => response.ok ? response.json() : []),
      fetch('/tests-api/api/feature/plan/plans', { cache: 'no-store' }).then((response) => response.ok ? response.json() : []),
      fetch('/launcher-api/api/ecosystems', { cache: 'no-store' }).then((response) => response.ok ? response.json() : []),
      fetch(`/tests-api/api/resources?projectId=${encodeURIComponent(project)}`, { cache: 'no-store' }).then((response) => response.ok ? response.json() : []),
    ]);

    const features = (featuresResult.status === 'fulfilled' && Array.isArray(featuresResult.value) ? featuresResult.value : [])
      .map((item) => typeof item === 'string' ? { feature: item } : item)
      .filter((item) => item && ownerOf(item.feature) === project);
    const plans = (plansResult.status === 'fulfilled' && Array.isArray(plansResult.value) ? plansResult.value : [])
      .filter((plan) => plan && (plan.projectId || ownerOf(plan.path || plan.plan)) === project);
    const ecosystems = (ecosystemsResult.status === 'fulfilled' && Array.isArray(ecosystemsResult.value) ? ecosystemsResult.value : [])
      .filter((ecosystem) => ecosystem.projectId === project);
    const resources = (resourcesResult.status === 'fulfilled' && Array.isArray(resourcesResult.value) ? resourcesResult.value : []);

    const ecosystemResources = await Promise.all(ecosystems.map(async (ecosystem) => {
      try {
        const response = await fetch(`/launcher-api/api/ecosystems/${encodeURIComponent(ecosystem.name)}/resources`, { cache: 'no-store' });
        return response.ok ? await response.json() : [];
      } catch (ignored) {
        return [];
      }
    }));

    const tree = emptyTree();
    ['ecosystems', 'tests', 'tests/features', 'tests/plans', 'tests/resources'].forEach((path) => ensureDir(tree, path));

    const currentFeature = params.get('feature') || '';
    const currentPlan = params.get('plan') || '';
    const currentEcosystem = params.get('ecosystem') || '';
    const resourceScope = params.get('scope') || 'test';
    const resourcePath = params.get('path') || '';

    features.forEach((item) => {
      const logical = item.feature;
      const rel = logical.slice(project.length + 1);
      addFile(tree, {
        path: `tests/features/${rel}`,
        icon: 'feature',
        href: featureHref(logical),
        current: page === 'feature-edit' && currentFeature === logical,
        title: `${project}/${logical}`,
      });
    });
    plans.forEach((item) => {
      const logical = item.path || item.plan;
      const rel = logical.slice(project.length + 1);
      addFile(tree, {
        path: `tests/plans/${rel}`,
        icon: 'plan',
        href: planHref(logical),
        current: page === 'plan-edit' && currentPlan === logical,
        title: `${project}/${logical}`,
      });
    });
    ecosystems.forEach((ecosystem) => {
      addFile(tree, {
        path: `ecosystems/${ecosystem.name}/${ecosystem.name}.json`,
        icon: 'ecosystem',
        href: ecosystemHref(ecosystem.name),
        current: page === 'ecosystem-edit' && currentEcosystem === ecosystem.name,
        title: `${project}/ecosystems/${ecosystem.name}/${ecosystem.name}.json`,
      });
    });
    resources.forEach((entry) => {
      addFile(tree, {
        path: `tests/resources/${entry.path}`,
        icon: 'file',
        href: resourceHref('test', entry.path),
        current: page === 'resource-edit' && resourceScope === 'test' && resourcePath === entry.path,
        title: `${project}/tests/resources/${entry.path}`,
        size: entry.size,
      });
    });
    ecosystems.forEach((ecosystem, index) => {
      (Array.isArray(ecosystemResources[index]) ? ecosystemResources[index] : []).forEach((entry) => {
        addFile(tree, {
          path: `ecosystems/${ecosystem.name}/resources/${entry.path}`,
          icon: 'file',
          href: resourceHref('ecosystem', entry.path, ecosystem.name),
          current: page === 'resource-edit' && resourceScope === 'ecosystem'
            && resourcePath === entry.path && params.get('ecosystem') === ecosystem.name,
          title: `${project}/ecosystems/${ecosystem.name}/resources/${entry.path}`,
          size: entry.size,
        });
      });
    });

    ecosystems.forEach((ecosystem) => ensureDir(tree, `ecosystems/${ecosystem.name}/resources`));
    markResourceRoot(tree, 'tests/resources', 'test');
    ecosystems.forEach((ecosystem) => markResourceRoot(tree, `ecosystems/${ecosystem.name}/resources`, 'ecosystem', ecosystem.name));

    const body = renderChildren(tree, 0);
    root.innerHTML = projectHeader() + `<div class="editor-tree-children"><div class="editor-tree-children-inner">${body || '<div class="editor-tree-empty">No project files</div>'}</div></div>`;
    bindToggles();
    bindFolderMenus();
  }

  setupSidebarResizer();
  load();
})();
