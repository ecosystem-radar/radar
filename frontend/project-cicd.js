(() => {
  'use strict';
  const params = new URLSearchParams(window.location.search);
  const projectName = params.get('project') || '';
  const state = { project: null, runners: [], timer: null };
  const $ = (id) => document.getElementById(id);

  async function api(path, options = {}) {
    const response = await fetch(path, {
      cache: 'no-store',
      headers: { Accept: 'application/json', ...(options.headers || {}) },
      ...options,
    });
    if (!response.ok) {
      let detail = await response.text();
      try { detail = JSON.parse(detail).message || detail; } catch (ignored) {}
      throw new Error(detail || `HTTP ${response.status}`);
    }
    return response.status === 204 ? null : response.json();
  }

  function setError(message) {
    $('cicdError').hidden = !message;
    $('cicdError').textContent = message || '';
  }

  function renderTree() {
    if (!state.project) return;
    $('projectTree').hidden = false;
    const current = $('projectTreeCurrent');
    current.textContent = state.project.name;
    current.href = `/project.html?project=${encodeURIComponent(state.project.name)}`;
    $('projectTreeSettings').href = `/project-settings.html?project=${encodeURIComponent(state.project.name)}`;
    $('projectTreeCicd').href = `/project-cicd.html?project=${encodeURIComponent(state.project.name)}`;
    $('projectTreeCicd').classList.add('is-current');
    $('cicdSettings').href = `/project-settings.html?project=${encodeURIComponent(state.project.name)}`;
    $('cicdBack').href = `/project.html?project=${encodeURIComponent(state.project.name)}`;
    $('projectCrumb').textContent = state.project.name;
    $('cicdMeta').textContent = `${state.project.name} · attach the runner that should execute its grounds`;
  }

  function statusLabel(status) {
    return { PENDING: 'waiting for runner', ATTACHED: 'attached', OFFLINE: 'offline' }[status] || status;
  }

  function runnerCommand(runner) {
    const central = `${window.location.protocol}//${window.location.hostname}:8090`;
    return `start-runner.sh --runner-id="${runner.id}" --central-url="${central}" --runner-name="${runner.name}" --runner-type="${runner.type}"`;
  }

  function renderRunners() {
    $('runnerCount').textContent = `${state.runners.length} runner${state.runners.length === 1 ? '' : 's'}`;
    if (!state.runners.length) {
      $('runnerList').innerHTML = '<div class="project-empty">No runners attached yet. Create one above and copy its id into the runner config.</div>';
      return;
    }
    $('runnerList').innerHTML = state.runners.map((runner) => `
      <div class="cicd-runner">
        <div class="cicd-runner-main">
          <div class="cicd-runner-name"><strong>${escapeHtml(runner.name)}</strong><span class="cicd-type">${escapeHtml(runner.type)}</span><span class="cicd-status ${runner.status === 'ATTACHED' ? 'is-on' : ''}">${statusLabel(runner.status)}</span></div>
          <div class="cicd-runner-id"><span>id</span><code>${escapeHtml(runner.id)}</code><button class="cicd-copy" type="button" data-copy="${escapeHtml(runner.id)}">copy</button></div>
          <div class="cicd-runner-command"><span>start</span><code>${escapeHtml(runnerCommand(runner))}</code><button class="cicd-copy" type="button" data-command="${escapeHtml(runnerCommand(runner))}">copy</button></div>
          <div class="cicd-runner-meta">${runner.lastSeenAt ? `last seen ${escapeHtml(new Date(runner.lastSeenAt).toLocaleString())}` : 'not seen yet'}</div>
        </div>
        <button class="btn btn-ghost cicd-remove" type="button" data-remove="${escapeHtml(runner.id)}">remove</button>
      </div>`).join('');
    document.querySelectorAll('[data-copy], [data-command]').forEach((button) => button.addEventListener('click', async () => {
      try { await navigator.clipboard.writeText(button.dataset.command || button.dataset.copy); button.textContent = 'copied'; setTimeout(() => button.textContent = 'copy', 1200); } catch (ignored) {}
    }));
    document.querySelectorAll('[data-remove]').forEach((button) => button.addEventListener('click', () => removeRunner(button.dataset.remove)));
  }

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[char]));
  }

  async function load() {
    setError('');
    try {
      const projects = await api('/api/projects');
      state.project = projects.find((project) => project.name === projectName);
      if (!state.project) throw new Error('Project not found');
      renderTree();
      state.runners = await api(`/api/projects/${state.project.id}/runners`);
      renderRunners();
      if (state.runners.some((runner) => runner.status === 'PENDING')) {
        state.timer = setTimeout(loadRunners, 5000);
      }
    } catch (error) {
      setError(error.message);
    }
  }

  async function loadRunners() {
    try {
      state.runners = await api(`/api/projects/${state.project.id}/runners`);
      renderRunners();
      if (state.runners.some((runner) => runner.status === 'PENDING')) {
        state.timer = setTimeout(loadRunners, 5000);
      }
    } catch (error) { setError(error.message); }
  }

  async function addRunner() {
    const name = $('runnerName').value.trim();
    if (!name) { setError('Runner name is required'); return; }
    setError('');
    $('addRunner').disabled = true;
    try {
      await api(`/api/projects/${state.project.id}/runners`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name, type: $('runnerType').value }),
      });
      $('runnerName').value = '';
      await loadRunners();
    } catch (error) {
      setError(error.message);
    } finally { $('addRunner').disabled = false; }
  }

  async function removeRunner(id) {
    if (!window.confirm('Remove this runner from the project?')) return;
    try {
      await api(`/api/projects/${state.project.id}/runners/${id}`, { method: 'DELETE' });
      await loadRunners();
    } catch (error) { setError(error.message); }
  }

  $('addRunner').addEventListener('click', addRunner);
  load();
})();
