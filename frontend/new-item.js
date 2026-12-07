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

  const $ = (id) => document.getElementById(id);
  const cleanPath = (value) => String(value || '').trim().replace(/^\/+|\/+$/g, '').replace(/\/+/g, '/');
  const slug = (value) => String(value || '').trim().toLowerCase()
    .replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '') || 'new-item';
  const showError = (el, message) => {
    el.hidden = false;
    el.textContent = message;
  };
  const clearError = (el) => {
    el.hidden = true;
    el.textContent = '';
  };
  const open = (dialog) => {
    if (typeof dialog.showModal === 'function') dialog.showModal();
    else dialog.setAttribute('open', '');
  };
  const close = (dialog) => {
    if (typeof dialog.close === 'function') dialog.close();
    else dialog.removeAttribute('open');
  };
  const joinPath = (...parts) => parts.map(cleanPath).filter(Boolean).join('/');
  const withFolder = (folder, file) => folder ? `${folder}/${file}` : file;
  const projectSelects = ['featureProjectSelect', 'planProjectSelect', 'ecosystemProjectSelect'];
  let defaultProject = 'radar-project';

  const projectsReady = (async () => {
    let projects = [];
    try {
      const [response, auth] = await Promise.all([
        fetch('/api/projects'),
        fetch('/api/auth/status').then((value) => value.json()).catch(() => ({})),
      ]);
      if (response.ok) projects = await response.json();
      if (auth?.defaultProject) defaultProject = auth.defaultProject;
    } catch (error) {
      projects = [];
    }
    if (!projects.some((project) => (project.projectId || project.name) === defaultProject)) {
      defaultProject = projects[0] ? (projects[0].projectId || projects[0].name) : 'radar-project';
    }
    for (const id of projectSelects) {
      const select = $(id);
      if (!select) continue;
      select.innerHTML = projects.length
        ? projects.map((project) => `<option value="${escapeHtml(project.projectId || project.name)}">${escapeHtml(project.projectId || project.name)}</option>`).join('')
        : '<option value="radar-project">radar-project</option>';
      select.value = defaultProject;
    }
  })();

  const escapeHtml = (value) => String(value ?? '')
    .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;').replaceAll("'", '&#39;');

  function bindPreview(projectId, pathId, nameId, previewId, suffix, root, repeatName) {
    const preview = $(previewId);
    if (!preview) return;
    const update = () => {
      const project = $(projectId)?.value || '';
      const folder = $(pathId)?.value || '';
      const name = $(nameId)?.value?.trim() || '';
      const slugName = name ? slug(name) : '';
      const file = project && name
        ? joinPath(project, root, folder, ...(repeatName ? [slugName, `${slugName}${suffix}`] : [`${slugName}${suffix}`]))
        : '';
      preview.innerHTML = file
        ? `Will be created at <strong>${escapeHtml(file)}</strong>`
        : 'Will be created in the selected project.';
    };
    ['input', 'change', 'keyup'].forEach((event) => {
      $(pathId)?.addEventListener(event, update);
      $(nameId)?.addEventListener(event, update);
      $(projectId)?.addEventListener(event, update);
    });
    projectsReady.then(update);
  }

  function bindDialog(buttonId, dialogId, errorId, closeId, createId, submit) {
    const button = $(buttonId);
    const dialog = $(dialogId);
    if (!button || !dialog) return;
    const error = $(errorId);
    button.addEventListener('click', () => { clearError(error); open(dialog); });
    $(closeId)?.addEventListener('click', () => close(dialog));
    dialog.addEventListener('click', (event) => {
      if (event.target === dialog) close(dialog);
    });
    $(createId)?.addEventListener('click', async () => {
      clearError(error);
      $(createId).disabled = true;
      try {
        await submit();
        close(dialog);
      } catch (err) {
        showError(error, err.message || String(err));
      } finally {
        $(createId).disabled = false;
      }
    });
  }

  async function post(url, body) {
    const response = await fetch(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify(body),
    });
    const text = await response.text();
    if (!response.ok) {
      let message = text;
      try { message = JSON.parse(text).error || JSON.parse(text).message || text; } catch { /* plain error */ }
      throw new Error(message || `HTTP ${response.status}`);
    }
    return text ? JSON.parse(text) : {};
  }

  bindPreview('featureProjectSelect', 'featurePathInput', 'featureNameInput', 'featureCreatePreview', '.rfreature', 'tests/features', false);

  bindDialog('newFeatureBtn', 'createFeatureDialog', 'featureCreateError', 'featureCancel', 'featureCreate', async () => {
    await projectsReady;
    const name = $('featureNameInput').value.trim();
    const project = $('featureProjectSelect').value;
    if (!project) throw new Error('Project is required.');
    if (!name) throw new Error('Feature name is required.');
    const file = joinPath(project, $('featurePathInput').value, `${slug(name)}.rfreature`);
    const content = `Feature: ${name}\n  ${name}.\n\n  Scenario: Example\n`;
    await post('/tests-api/api/feature/source', { feature: file, content });
    window.location.href = `/feature-edit.html?feature=${encodeURIComponent(file)}`;
  });

  bindPreview('planProjectSelect', 'planPathInput', 'planNameInput', 'planCreatePreview', '.yaml', 'tests/plans', false);

  bindDialog('newPlanBtn', 'createPlanDialog', 'planCreateError', 'planCancel', 'planCreate', async () => {
    await projectsReady;
    const name = $('planNameInput').value.trim();
    const project = $('planProjectSelect').value;
    if (!project) throw new Error('Project is required.');
    if (!name) throw new Error('Plan name is required.');
    const file = joinPath(project, $('planPathInput').value, `${slug(name)}.yaml`);
    const content = `name: ${slug(name)}\ndisplayName: ${name}\ndescription: \nfeatures: []\n`;
    await post('/tests-api/api/feature/plan/source', { plan: file, content });
    window.location.href = `/plan-edit.html?plan=${encodeURIComponent(file)}`;
  });

  bindPreview('ecosystemProjectSelect', 'ecosystemPathInput', 'ecosystemNameInput', 'ecosystemCreatePreview', '.json', 'ecosystems', true);

  bindDialog('newEcosystemBtn', 'createEcosystemDialog', 'ecosystemCreateError', 'ecosystemCancel', 'ecosystemCreate', async () => {
    await projectsReady;
    const name = $('ecosystemNameInput').value.trim();
    const project = $('ecosystemProjectSelect').value;
    if (!project) throw new Error('Project is required.');
    if (!name) throw new Error('Ecosystem name is required.');
    const folder = cleanPath($('ecosystemPathInput').value);
    const ecosystem = joinPath(folder, slug(name));
    const content = JSON.stringify({ name: slug(name) }, null, 2) + '\n';
    await post('/launcher-api/api/ecosystems/source', { projectId: project, name: ecosystem, content });
    window.location.href = `/ecosystem-edit.html?ecosystem=${encodeURIComponent(ecosystem)}`;
  });
})();
