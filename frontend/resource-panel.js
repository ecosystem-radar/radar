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

  const MAX_BYTES = 1024 * 1024;

  const CARET_ICON = '<svg viewBox="0 0 16 16" aria-hidden="true"><path d="M6 4l4 4-4 4"/></svg>';
  const FOLDER_ICON = '<svg viewBox="0 0 16 16" aria-hidden="true"><path d="M1.5 3.5h4.2l1.3 1.6h7.5v8h-13z"/></svg>';
  const FILE_ICON = '<svg viewBox="0 0 16 16" aria-hidden="true"><path d="M4 1.5h5.2L12 4.3v10.2H4z"/><path d="M9 1.8v2.8h2.8"/></svg>';
  const LOCK_ICON = '<svg viewBox="0 0 16 16" aria-hidden="true"><rect x="3.6" y="7" width="8.8" height="6.2" rx="1"/><path d="M6 7V5.4a2 2 0 0 1 4 0V7"/></svg>';

  const escapeHtml = (value) => String(value ?? '')
    .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;').replaceAll("'", '&#39;');

  const formatSize = (size) => {
    const bytes = Number(size);
    if (!Number.isFinite(bytes) || bytes < 0) return '';
    if (bytes < 1024) return `${bytes} B`;
    if (bytes < MAX_BYTES) return `${(bytes / 1024).toFixed(1)} KB`;
    return `${(bytes / MAX_BYTES).toFixed(1)} MB`;
  };

  const blockedMessage = (entry) => {
    if (!entry) return 'Select a resource file.';
    if (entry.kind === 'image') return 'File is too large to open in the browser: images are not editable.';
    if (entry.kind === 'audio') return 'File is too large to open in the browser: audio files are not editable.';
    if (entry.size > MAX_BYTES) return `File is too large to open in the browser: ${formatSize(entry.size)} exceeds 1 MB.`;
    if (entry.kind !== 'text') return 'File is too large to open in the browser: binary files are not editable.';
    return '';
  };

  function buildTree(entries) {
    const root = { path: '', dirs: new Map(), files: [] };
    entries.forEach((entry) => {
      const parts = String(entry.path || '').split('/').filter(Boolean);
      let node = root;
      parts.slice(0, -1).forEach((part) => {
        const path = node.path ? `${node.path}/${part}` : part;
        if (!node.dirs.has(part)) node.dirs.set(part, { path, dirs: new Map(), files: [] });
        node = node.dirs.get(part);
      });
      node.files.push(entry);
    });
    return root;
  }

  function countFiles(node) {
    let total = node.files.length;
    node.dirs.forEach((child) => { total += countFiles(child); });
    return total;
  }

  function mount(root, options) {
    if (!root) return;
    const readOnly = Boolean(options.readOnly);
    root.hidden = false;
    root.innerHTML = `
      <div class="resource-panel-head">
        <div>
          <div class="eyebrow">RESOURCES</div>
          <h2>Resource files</h2>
        </div>
        <div class="resource-panel-actions">
          <span class="resource-panel-status" id="resourceStatus">loading…</span>
          <button class="btn btn-ghost" id="resourceRefresh" type="button">Refresh</button>
        </div>
      </div>
      <div class="resource-panel-body">
        <div class="resource-tree" id="resourceTree" role="tree" aria-label="Available resources"></div>
        <div class="resource-editor">
          <div class="resource-editor-head">
            <code id="resourcePath">select a file</code>
            <span class="resource-meta" id="resourceMeta"></span>
          </div>
          <textarea class="resource-text" id="resourceText" spellcheck="false" disabled
                    placeholder="Pick a text resource to view and edit it."></textarea>
          <div class="resource-editor-foot">
            <span class="resource-message" id="resourceMessage">File is too large to open in the browser when it is an image, audio, binary or over 1 MB.</span>
            <button class="btn btn-ghost resource-save" id="resourceSave" type="button" disabled>Save</button>
          </div>
        </div>
      </div>`;

    const statusEl = root.querySelector('#resourceStatus');
    const treeEl = root.querySelector('#resourceTree');
    const pathEl = root.querySelector('#resourcePath');
    const metaEl = root.querySelector('#resourceMeta');
    const textEl = root.querySelector('#resourceText');
    const messageEl = root.querySelector('#resourceMessage');
    const saveBtn = root.querySelector('#resourceSave');
    const refreshBtn = root.querySelector('#resourceRefresh');
    saveBtn.title = readOnly ? 'Open a draft first to save changes' : '';

    let entries = [];
    let selected = null;
    const expanded = new Set();
    let treeInitialized = false;

    const setMessage = (text, warn = false) => {
      messageEl.textContent = text;
      messageEl.classList.toggle('is-warn', warn);
    };

    const folderRow = (row) => `
      <button class="tree-row is-dir ${row.open ? 'is-open' : ''}" type="button" role="treeitem"
              aria-expanded="${row.open}" data-dir="${escapeHtml(row.path)}" style="--depth:${row.depth}">
        <span class="tree-caret ${row.open ? 'is-open' : ''}">${CARET_ICON}</span>
        <span class="tree-icon">${FOLDER_ICON}</span>
        <span class="tree-name">${escapeHtml(row.name)}</span>
        <span class="tree-badge">${row.count}</span>
      </button>`;

    const fileRow = (row) => {
      const entry = row.entry;
      const blocked = !entry.editable;
      const badge = blocked ? (entry.kind || 'file') : formatSize(entry.size);
      const active = selected && selected.path === entry.path;
      return `
        <button class="tree-row is-file ${blocked ? 'is-blocked' : ''} ${active ? 'is-active' : ''}"
                type="button" role="treeitem" data-path="${escapeHtml(entry.path)}"
                title="${escapeHtml(blocked ? blockedMessage(entry) : entry.path)}"
                style="--depth:${row.depth}">
          <span class="tree-caret is-empty"></span>
          <span class="tree-icon ${blocked ? 'is-locked' : ''}">${blocked ? LOCK_ICON : FILE_ICON}</span>
          <span class="tree-name">${escapeHtml(row.name)}</span>
          <span class="tree-badge ${blocked ? 'is-locked' : ''}">${escapeHtml(badge)}</span>
        </button>`;
    };

    function flatten(node, depth, out) {
      [...node.dirs.values()]
        .sort((left, right) => left.path.localeCompare(right.path))
        .forEach((child) => {
          const open = expanded.has(child.path);
          out.push({
            type: 'dir', path: child.path, name: child.path.split('/').pop(),
            depth, open, count: countFiles(child),
          });
          if (open) flatten(child, depth + 1, out);
        });
      node.files
        .slice()
        .sort((left, right) => left.path.localeCompare(right.path))
        .forEach((entry) => {
          out.push({ type: 'file', entry, name: entry.path.split('/').pop(), depth });
        });
    }

    function renderTree() {
      if (!entries.length) {
        treeEl.innerHTML = '<p class="resource-empty">No resource files in this scope.</p>';
        return;
      }
      const tree = buildTree(entries);
      if (!treeInitialized) {
        const autoExpand = (node, depth) => {
          if (depth > 1) return;
          node.dirs.forEach((child) => {
            expanded.add(child.path);
            autoExpand(child, depth + 1);
          });
        };
        autoExpand(tree, 0);
        treeInitialized = true;
      }
      const rows = [];
      flatten(tree, 0, rows);
      treeEl.innerHTML = rows
        .map((row) => (row.type === 'dir' ? folderRow(row) : fileRow(row)))
        .join('');
    }

    async function select(entry) {
      selected = entry;
      renderTree();
      pathEl.textContent = entry.path;
      metaEl.textContent = `${entry.kind || 'file'} · ${formatSize(entry.size)}`;
      textEl.value = '';
      textEl.disabled = true;
      saveBtn.disabled = true;
      const blocked = blockedMessage(entry);
      if (blocked) {
        setMessage(blocked, true);
        return;
      }
      setMessage('opening…');
      try {
        const response = await fetch(options.fileUrl(entry.path), { cache: 'no-store' });
        if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
        const file = await response.json();
        if (!file.editable) {
          setMessage(blockedMessage(file) || 'File is too large to open in the browser.', true);
          return;
        }
        textEl.value = file.content || '';
        textEl.readOnly = readOnly;
        textEl.disabled = false;
        saveBtn.disabled = readOnly;
        setMessage(readOnly
          ? `${file.kind || 'text'} · ${formatSize(file.size)} · read-only · open a draft to edit`
          : `${file.kind || 'text'} · ${formatSize(file.size)} · editable`);
      } catch (error) {
        setMessage(`Could not open file: ${error.message || 'request failed'}`, true);
      }
    }

    async function save() {
      if (!selected || readOnly) return;
      const request = options.save(selected.path, textEl.value);
      saveBtn.disabled = true;
      setMessage('saving…');
      try {
        const response = await fetch(request.url, request.options);
        if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
        const file = await response.json().catch(() => ({}));
        if (file && Number.isFinite(Number(file.size))) {
          selected.size = Number(file.size);
          const item = entries.find((entry) => entry.path === selected.path);
          if (item) item.size = selected.size;
          renderTree();
          metaEl.textContent = `${selected.kind || 'file'} · ${formatSize(selected.size)}`;
        }
        setMessage('Saved.');
      } catch (error) {
        setMessage(`Could not save file: ${error.message || 'request failed'}`, true);
      } finally {
        saveBtn.disabled = readOnly || !selected?.editable;
      }
    }

    async function refresh() {
      statusEl.textContent = 'loading…';
      try {
        const response = await fetch(options.listUrl, { cache: 'no-store' });
        if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
        const body = await response.json();
        entries = Array.isArray(body) ? body : [];
        renderTree();
        statusEl.textContent = `${entries.length} file(s)`;
      } catch (error) {
        entries = [];
        treeEl.innerHTML = `<p class="resource-empty">Could not load resources: ${escapeHtml(error.message || 'request failed')}</p>`;
        statusEl.textContent = 'unavailable';
      }
    }

    treeEl.addEventListener('click', (event) => {
      const row = event.target.closest('.tree-row');
      if (!row) return;
      if (row.dataset.dir !== undefined) {
        const dir = row.dataset.dir;
        if (expanded.has(dir)) expanded.delete(dir); else expanded.add(dir);
        renderTree();
        return;
      }
      const entry = entries.find((item) => item.path === row.dataset.path);
      if (entry) select(entry);
    });
    saveBtn.addEventListener('click', save);
    refreshBtn.addEventListener('click', refresh);
    refresh();
  }

  function mountTests(root, projectId, readOnly = false) {
    const project = projectId || 'radar-project';
    const query = `projectId=${encodeURIComponent(project)}`;
    mount(root, {
      listUrl: `/tests-api/api/resources?${query}`,
      fileUrl: (path) => `/tests-api/api/resources/file?${query}&path=${encodeURIComponent(path)}`,
      save: (path, content) => ({
        url: '/tests-api/api/resources/file',
        options: {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ projectId: project, path, content }),
        },
      }),
      readOnly,
    });
  }

  function mountEcosystem(root, ecosystem, readOnly = false) {
    const name = encodeURIComponent(ecosystem || '');
    mount(root, {
      listUrl: `/launcher-api/api/ecosystems/${name}/resources`,
      fileUrl: (path) => `/launcher-api/api/ecosystems/${name}/resource?path=${encodeURIComponent(path)}`,
      save: (path, content) => ({
        url: `/launcher-api/api/ecosystems/${name}/resources`,
        options: {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ path, content }),
        },
      }),
      readOnly,
    });
  }

  window.RadarResourcePanel = { mountTests, mountEcosystem };
})();
