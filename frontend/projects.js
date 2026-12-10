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
  let projects = [];
  let pending = null;

  async function load() {
    $('projectsError').hidden = true;
    try {
      const response = await fetch('/api/projects');
      if (response.status === 401) {
        $('projectsList').innerHTML = '<div class="empty-inline">Login to see projects.</div>';
        return;
      }
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      projects = await response.json();
      render();
    } catch (error) {
      $('projectsError').hidden = false;
      $('projectsError').textContent = error.message;
    }
  }

  function render() {
    $('projectCount').textContent = `${projects.length} project${projects.length === 1 ? '' : 's'}`;
    if (!projects.length) {
      $('projectsList').innerHTML = '<div class="empty-inline">No projects yet. Add your first project.</div>';
      return;
    }
    $('projectsList').innerHTML = projects.map((project) => `
      <article class="project-row is-openable" data-project-id="${escapeHtml(project.projectId || project.name)}" tabindex="0" role="link">
        <div class="project-main"><div class="project-icon"><svg class="icon"><use href="#i-boxes"/></svg></div><div><strong><a class="project-link" href="/project.html?project=${encodeURIComponent(project.projectId || project.name)}">${escapeHtml(project.projectId || project.name)}</a></strong><small>${escapeHtml(project.builtIn ? 'built-in' : project.integrationType === 'local_simlink' ? 'attached · draft mode' : project.integrationType || 'not configured')}</small></div></div>
        <div class="project-stats"><span><b>${project.ecosystems ?? 0}</b> ecosystems</span><span><b>${project.plans ?? 0}</b> plans</span><span><b>${project.features ?? 0}</b> features</span></div>
        ${project.builtIn ? '<span class="project-builtin">built-in</span>' : `<button class="project-delete" type="button" data-project="${project.id}" data-name="${escapeHtml(project.name)}" title="Remove project"><svg class="icon"><use href="#i-minus"/></svg></button>`}
      </article>`).join('');
    document.querySelectorAll('.project-delete').forEach((button) => {
      button.addEventListener('click', () => {
        pending = { id: button.dataset.project, name: button.dataset.name };
        $('removeProjectName').textContent = pending.name;
        $('removeProjectError').hidden = true;
        $('removeProjectDialog').showModal();
      });
    });
    document.querySelectorAll('.project-row.is-openable').forEach((row) => {
      const open = () => {
        if (row.dataset.projectId) {
          window.location.href = `/project.html?project=${encodeURIComponent(row.dataset.projectId)}`;
        }
      };
      row.addEventListener('click', (event) => {
        if (event.target.closest('.project-delete')) return;
        open();
      });
      row.addEventListener('keydown', (event) => {
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault();
          open();
        }
      });
    });
  }

  async function remove() {
    if (!pending) return;
    const confirm = $('removeProjectConfirm');
    confirm.disabled = true;
    $('removeProjectError').hidden = true;
    try {
      const response = await fetch(`/api/projects/${encodeURIComponent(pending.id)}`, { method: 'DELETE' });
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      $('removeProjectDialog').close();
      pending = null;
      await load();
    } catch (error) {
      $('removeProjectError').hidden = false;
      $('removeProjectError').textContent = error.message;
    } finally {
      confirm.disabled = false;
    }
  }

  function toggleAddType() {
    const git = $('addProjectType').value === 'git';
    $('addGitFields').hidden = !git;
    $('addLocalFields').hidden = git;
    $('addProjectCreate').hidden = !git;
  }

  function openAddDialog() {
    $('addProjectForm').reset();
    $('addProjectType').value = 'git';
    toggleAddType();
    $('addProjectError').hidden = true;
    $('addProjectDialog').showModal();
  }

  async function addProject(event) {
    event.preventDefault();
    if ($('addProjectType').value !== 'git') return;
    const button = $('addProjectCreate');
    const url = $('addGitUrl').value.trim();
    if (!url) {
      showAddError('Repository URL is required.');
      return;
    }
    button.disabled = true;
    button.classList.add('is-loading');
    button.textContent = 'Checking out…';
    $('addProjectError').hidden = true;
    try {
      const response = await fetch('/api/projects/attachRemoteGitProject', {
        method: 'POST',
        headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
        body: JSON.stringify({
          url,
          token: $('addGitToken').value,
          branch: $('addGitBranch').value.trim() || 'main',
        }),
      });
      if (!response.ok) {
        let message = await response.text();
        try { message = JSON.parse(message).message || message; } catch (ignored) {}
        throw new Error(message || `HTTP ${response.status}`);
      }
      const project = await response.json();
      window.location.href = `/project.html?project=${encodeURIComponent(project.name)}`;
    } catch (error) {
      if (/radar-config|radar project structure/i.test(error.message)) {
        $('addProjectDialog').close();
        $('missingRadarDialog').showModal();
        return;
      }
      showAddError(`Could not check out project: ${error.message}`);
    } finally {
      button.disabled = false;
      button.classList.remove('is-loading');
      button.textContent = 'Create project';
    }
  }

  function showAddError(message) {
    $('addProjectError').hidden = false;
    $('addProjectError').textContent = message;
  }

  $('addProjectBtn')?.addEventListener('click', openAddDialog);
  $('addProjectClose')?.addEventListener('click', () => $('addProjectDialog').close());
  $('addProjectCancel')?.addEventListener('click', () => $('addProjectDialog').close());
  $('addProjectType')?.addEventListener('change', toggleAddType);
  $('addProjectForm')?.addEventListener('submit', addProject);
  $('addProjectDialog')?.addEventListener('click', (event) => {
    if (event.target === $('addProjectDialog')) $('addProjectDialog').close();
  });
  $('missingRadarClose')?.addEventListener('click', () => $('missingRadarDialog').close());
  $('missingRadarDone')?.addEventListener('click', () => $('missingRadarDialog').close());
  $('missingRadarDialog')?.addEventListener('click', (event) => {
    if (event.target === $('missingRadarDialog')) $('missingRadarDialog').close();
  });

  $('removeProjectCancel')?.addEventListener('click', () => $('removeProjectDialog').close());
  $('removeProjectConfirm')?.addEventListener('click', remove);
  $('removeProjectDialog')?.addEventListener('click', (event) => {
    if (event.target === $('removeProjectDialog')) $('removeProjectDialog').close();
  });
  load();

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[char]));
  }
})();
