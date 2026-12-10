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
  const scope = params.get('scope') === 'ecosystem' ? 'ecosystem' : 'test';
  const ecosystem = params.get('ecosystem') || '';
  const resourcePath = params.get('path') || '';
  const nameEl = document.getElementById('resourceName');
  const pathEl = document.getElementById('resourcePath');
  const kindEl = document.getElementById('resourceKind');
  const statusEl = document.getElementById('resourceStatus');
  const metaEl = document.getElementById('resourceMeta');
  const textEl = document.getElementById('resourceText');
  const noteEl = document.getElementById('resourceNote');
  const saveBtn = document.getElementById('resourceSave');
  const errorEl = document.getElementById('resourceError');
  const back = document.getElementById('resourceBack');

  const basename = (path) => String(path || '').split('/').pop() || 'resource';
  const formatSize = (size) => {
    const bytes = Number(size);
    if (!Number.isFinite(bytes) || bytes < 0) return '';
    if (bytes < 1024) return `${bytes} B`;
    return `${(bytes / 1024).toFixed(1)} KB`;
  };

  if (back && project) back.href = `/project.html?project=${encodeURIComponent(project)}`;
  const crumb = document.getElementById('projectCrumb');
  if (crumb) {
    crumb.textContent = project || 'Project';
    crumb.href = project ? `/project.html?project=${encodeURIComponent(project)}` : '/projects.html';
  }

  if (!project || !resourcePath) {
    errorEl.hidden = false;
    errorEl.textContent = 'No resource selected. Open this page from the project tree.';
    nameEl.textContent = 'Resource';
    statusEl.textContent = 'missing file';
    return;
  }

  const displayPath = scope === 'ecosystem'
    ? `${project}/ecosystems/${ecosystem}/resources/${resourcePath}`
    : `${project}/tests/resources/${resourcePath}`;
  nameEl.textContent = basename(resourcePath);
  pathEl.textContent = displayPath;
  document.title = `Radar · ${basename(resourcePath)}`;

  const readUrl = scope === 'ecosystem'
    ? `/launcher-api/api/ecosystems/${encodeURIComponent(ecosystem)}/resource?path=${encodeURIComponent(resourcePath)}`
    : `/tests-api/api/resources/file?projectId=${encodeURIComponent(project)}&path=${encodeURIComponent(resourcePath)}`;

  function setNote(text, warn = false) {
    noteEl.textContent = text;
    noteEl.classList.toggle('is-warn', warn);
  }

  function setMeta(file) {
    kindEl.textContent = file.kind || 'file';
    metaEl.textContent = formatSize(file.size);
    statusEl.textContent = file.editable ? 'editable' : 'read-only';
  }

  async function load() {
    statusEl.textContent = 'loading…';
    try {
      const response = await fetch(readUrl, { cache: 'no-store' });
      const body = await response.text();
      if (!response.ok) throw new Error(body || `HTTP ${response.status}`);
      const file = body ? JSON.parse(body) : {};
      setMeta(file);
      if (file.editable) {
        textEl.value = file.content || '';
        textEl.disabled = false;
        saveBtn.disabled = false;
        setNote(`${file.kind || 'text'} · ${formatSize(file.size)} · edit and save`);
      } else {
        textEl.value = '';
        textEl.disabled = true;
        saveBtn.disabled = true;
        setNote(`Preview is not available for ${file.kind || 'this file'}. The file is read-only in the browser.`, true);
      }
    } catch (error) {
      errorEl.hidden = false;
      errorEl.textContent = `Could not open resource: ${error.message}`;
      statusEl.textContent = 'unavailable';
      setNote('The file could not be loaded.', true);
    }
  }

  async function save() {
    if (textEl.disabled) return;
    saveBtn.disabled = true;
    statusEl.textContent = 'saving…';
    errorEl.hidden = true;
    try {
      const request = scope === 'ecosystem'
        ? {
            url: `/launcher-api/api/ecosystems/${encodeURIComponent(ecosystem)}/resources`,
            method: 'POST',
            body: { path: resourcePath, content: textEl.value },
          }
        : {
            url: '/tests-api/api/resources/file',
            method: 'PUT',
            body: { projectId: project, path: resourcePath, content: textEl.value },
          };
      const response = await fetch(request.url, {
        method: request.method,
        headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
        body: JSON.stringify(request.body),
      });
      const body = await response.text();
      if (!response.ok) throw new Error(body || `HTTP ${response.status}`);
      const file = body ? JSON.parse(body) : {};
      setMeta(file);
      setNote(`Saved · ${file.kind || 'text'} · ${formatSize(file.size)}`);
      statusEl.textContent = 'saved';
    } catch (error) {
      errorEl.hidden = false;
      errorEl.textContent = `Could not save resource: ${error.message}`;
      statusEl.textContent = 'save failed';
    } finally {
      saveBtn.disabled = textEl.disabled;
    }
  }

  saveBtn.addEventListener('click', save);
  load();
})();
