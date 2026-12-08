(() => {
  'use strict';
  const params = new URLSearchParams(window.location.search);
  const projectName = params.get('project') || '';
  const state = { project: null, settings: null, timer: null };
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
    $('settingsError').hidden = !message;
    $('settingsError').textContent = message || '';
  }

  function renderTree() {
    if (!state.project) return;
    $('projectTree').hidden = false;
    const current = $('projectTreeCurrent');
    current.textContent = state.project.name;
    current.href = `/project.html?project=${encodeURIComponent(state.project.name)}`;
    $('projectTreeSettings').href = `/project-settings.html?project=${encodeURIComponent(state.project.name)}`;
    if ($('projectTreeCicd')) $('projectTreeCicd').href = `/project-cicd.html?project=${encodeURIComponent(projectName || state.project?.name || '')}`;
    $('projectTreeSettings').classList.add('is-current');
    $('settingsBack').href = `/project.html?project=${encodeURIComponent(state.project.name)}`;
  }

  function render() {
    const s = state.settings;
    if (!s) return;
    renderTree();
    $('settingsName').textContent = s.name;
    const crumb = $('projectCrumb');
    if (crumb) crumb.textContent = s.name;
    $('settingsMeta').textContent = s.folderPath || 'Managed by radar';
    $('settingsType').textContent = s.integrationType || 'integration';
    $('settingsProjectName').value = s.name || '';
    const git = s.integrationType === 'git';
    $('gitSettings').hidden = !git;
    $('localSettings').hidden = git;
    $('settingsFolder').textContent = s.folderPath || '—';
    if (git) {
      $('settingsGitUrl').value = s.gitUrl || '';
      $('settingsToken').value = '';
      $('settingsToken').placeholder = s.hasToken ? 'saved — leave blank to keep' : 'GitLab access token';
      $('settingsBranch').value = s.branch || 'main';
      $('settingsRadarPath').value = s.radarPath || '.';
      $('settingsWebhookUrl').value = `${window.location.origin}${s.webhookUrl || ''}`;
      $('settingsWebhookSecret').value = '';
      $('settingsWebhookSecret').placeholder = s.hasWebhookSecret ? 'saved — leave blank to keep' : 'optional webhook secret';
      $('settingsCheckoutState').textContent = stateLabel(s.checkoutState);
      $('settingsCheckoutError').textContent = s.checkoutError || '';
      $('settingsCheckout').disabled = s.checkoutState === 'CHECKING_OUT';
    }
  }

  function stateLabel(value) {
    return {
      READY: 'Ready', CHECKING_OUT: 'Checking out…', FAILED: 'Checkout failed',
    }[value] || 'Not checked out yet';
  }

  async function load() {
    setError('');
    try {
      const projects = await api('/api/projects');
      state.project = projects.find((project) => project.name === projectName);
      if (!state.project) throw new Error('Project not found');
      state.settings = await api(`/api/projects/${state.project.id}/settings`);
      render();
      if (state.settings.integrationType === 'git') {
        if (state.settings.checkoutState === 'CHECKING_OUT') pollCheckout();
        else if (!state.settings.hasWebhookSecret) startCheckout();
      }
    } catch (error) {
      setError(error.message);
    }
  }

  async function save() {
    const button = $('settingsSave');
    button.disabled = true;
    setError('');
    $('settingsSuccess').hidden = true;
    try {
      const body = { name: $('settingsProjectName').value.trim() };
      if (state.settings.integrationType === 'git') {
        body.gitUrl = $('settingsGitUrl').value.trim();
        body.token = $('settingsToken').value;
        body.branch = $('settingsBranch').value.trim();
        body.radarPath = $('settingsRadarPath').value.trim();
        body.webhookSecret = $('settingsWebhookSecret').value;
      }
      state.settings = await api(`/api/projects/${state.project.id}/settings`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
      });
      state.project.name = state.settings.name;
      history.replaceState(null, '', `/project-settings.html?project=${encodeURIComponent(state.settings.name)}`);
      $('settingsSuccess').hidden = false;
      render();
      if (state.settings.integrationType === 'git') {
        startCheckout();
      }
    } catch (error) {
      setError(`Could not save settings: ${error.message}`);
    } finally {
      button.disabled = false;
    }
  }

  function startCheckout() {
    if (state.timer) clearTimeout(state.timer);
    $('settingsCheckout').disabled = true;
    $('settingsCheckoutState').textContent = 'Checking out…';
    api(`/api/projects/${state.project.id}/checkout`, { method: 'POST' })
      .then((settings) => { state.settings = settings; render(); pollCheckout(); })
      .catch((error) => {
        $('settingsCheckoutState').textContent = 'Checkout failed';
        $('settingsCheckoutError').textContent = error.message;
        $('settingsCheckout').disabled = false;
      });
  }

  async function pollCheckout() {
    try {
      state.settings = await api(`/api/projects/${state.project.id}/settings`);
      render();
      if (state.settings.checkoutState === 'CHECKING_OUT') {
        state.timer = setTimeout(pollCheckout, 1000);
      }
    } catch (error) {
      $('settingsCheckoutError').textContent = error.message;
    }
  }

  $('settingsSave').addEventListener('click', save);
  $('settingsCheckout').addEventListener('click', startCheckout);
  load();
})();
